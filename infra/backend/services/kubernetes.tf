# ---------------------------------------------------------------------------
# Installs the Helm chart k8s/ecommerce-backend into the EKS cluster, in the
# namespace "ecommerce": per service a Deployment, a Service, a ServiceAccount
# and a TargetGroupBinding, plus one Secret.
#
# Same flow as with ECS: the deploy workflow writes the new image tag to SSM
# and runs this layer; Helm then rolls the pods over to the new images.
# ---------------------------------------------------------------------------

locals {
  namespace = var.project

  db_login = jsondecode(data.aws_secretsmanager_secret_version.db.secret_string)

  helm_values = {
    image = {
      repository = data.aws_ecr_repository.backend.repository_url
      tag        = local.image_tag
    }
    replicas = var.replicas
    commonEnv = merge(local.service_urls, {
      CORS_ALLOWED_ORIGINS                     = local.cors_allowed_origins
      COOKIE_SECURE                            = tostring(local.cookie_secure)
      ADMIN_EMAILS                             = var.admin_emails
      AWS_ENABLED                              = "false" # order + product turn it on (pod_identity.tf)
      AWS_REGION                               = var.region
      SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE = "4" # small DB pools: the db.t4g.micro has few connections
      SPRING_DATASOURCE_HIKARI_MINIMUMIDLE     = "1"
    })
    services = {
      for name, svc in local.services : name => {
        port = svc.port
        path = svc.path
        env = merge(
          { DB_URL = "jdbc:mysql://${data.aws_db_instance.mysql.address}:${data.aws_db_instance.mysql.port}/${svc.database}?createDatabaseIfNotExist=true" },
          lookup(local.aws_env, name, {}),
        )
        targetGroupArn = aws_lb_target_group.service[name].arn
      }
    }
  }
}

provider "helm" {
  kubernetes = {
    host                   = data.aws_eks_cluster.main.endpoint
    cluster_ca_certificate = base64decode(data.aws_eks_cluster.main.certificate_authority[0].data)
    # Log in with the AWS credentials Terraform already has (fresh token each time).
    exec = {
      api_version = "client.authentication.k8s.io/v1beta1"
      command     = "aws"
      args        = ["eks", "get-token", "--region", var.region, "--cluster-name", data.aws_eks_cluster.main.name]
    }
  }
}

resource "helm_release" "backend" {
  name             = "backend"
  chart            = "${path.module}/../../../k8s/ecommerce-backend"
  namespace        = local.namespace
  create_namespace = true

  values = [
    yamlencode(local.helm_values),
    # The four secrets, as a separate (hidden in plans) block of values. Not
    # set_sensitive: Helm's --set syntax would garble passwords with commas.
    yamlencode({
      secrets = {
        JWT_SECRET       = data.aws_secretsmanager_secret_version.jwt.secret_string
        INTERNAL_API_KEY = data.aws_secretsmanager_secret_version.internal_api_key.secret_string
        DB_USERNAME      = local.db_login.username
        DB_PASSWORD      = local.db_login.password
      }
    }),
  ]

  # Wait until every pod is ready (~3-5 min); if they never get there, roll
  # back to the previous release (what the ECS circuit breaker did).
  wait            = true
  timeout         = 900
  atomic          = true
  cleanup_on_fail = true

  # Roles must exist before pods start, or the SDK finds no credentials.
  depends_on = [
    aws_eks_pod_identity_association.pod,
    aws_iam_role_policy.pod,
    aws_lb_listener_rule.service,
  ]
}
