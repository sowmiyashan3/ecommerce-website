# The backend on EKS is deployed by Argo CD (gitops layer). Terraform only:
# - makes the Secret with the 4 secret values (never in git)
# - makes the Argo CD Application: "run the chart k8s/ecommerce-backend from
#   GitHub main with these values + the image tag from image-tag.yaml on the
#   deploy branch". The deploy workflow updates that file; Argo CD rolls out.

locals {
  namespace   = var.project
  secret_name = "${var.project}-secrets"

  db_login = jsondecode(data.aws_secretsmanager_secret_version.db.secret_string)

  helm_values = {
    image = {
      repository = data.aws_ecr_repository.backend.repository_url # tag comes from git
    }
    secretName = local.secret_name
    replicas   = var.replicas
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

provider "kubernetes" {
  host                   = data.aws_eks_cluster.main.endpoint
  cluster_ca_certificate = base64decode(data.aws_eks_cluster.main.certificate_authority[0].data)
  # Log in with the AWS credentials Terraform already has (fresh token each time)
  exec {
    api_version = "client.authentication.k8s.io/v1beta1"
    command     = "aws"
    args        = ["eks", "get-token", "--region", var.region, "--cluster-name", data.aws_eks_cluster.main.name]
  }
}

# The 4 secrets for every pod (Secret "ecommerce-secrets"), from Secrets Manager.
# Installed with Helm (small chart k8s/ecommerce-secrets) so the namespace is
# made if it's missing; never in git.
resource "helm_release" "secrets" {
  name             = "backend-secrets"
  chart            = "${path.module}/../../../k8s/ecommerce-secrets"
  namespace        = local.namespace
  create_namespace = true

  # Not set_sensitive: Helm's --set syntax would garble passwords with commas
  values = [yamlencode({
    name = local.secret_name
    secrets = {
      JWT_SECRET       = data.aws_secretsmanager_secret_version.jwt.secret_string
      INTERNAL_API_KEY = data.aws_secretsmanager_secret_version.internal_api_key.secret_string
      DB_USERNAME      = local.db_login.username
      DB_PASSWORD      = local.db_login.password
    }
  })]
}

# What Argo CD should run
resource "kubernetes_manifest" "backend_app" {
  manifest = {
    apiVersion = "argoproj.io/v1alpha1"
    kind       = "Application"
    metadata = {
      name      = "backend"
      namespace = "argocd"
      # deleting the app (terraform destroy) also deletes its pods
      finalizers = ["resources-finalizer.argocd.argoproj.io"]
    }
    spec = {
      project = "default"
      sources = [
        {
          # the chart, from main
          repoURL        = var.git_repo_url
          targetRevision = "main"
          path           = "k8s/ecommerce-backend"
          helm = {
            releaseName = "backend"
            valueFiles  = ["$values/image-tag.yaml"]
            values      = yamlencode(local.helm_values)
          }
        },
        {
          # image-tag.yaml, from the deploy branch
          repoURL        = var.git_repo_url
          targetRevision = var.deploy_branch
          ref            = "values"
        },
      ]
      destination = {
        server    = "https://kubernetes.default.svc"
        namespace = local.namespace
      }
      syncPolicy = {
        syncOptions = ["CreateNamespace=true"]
        automated = {
          prune    = true # delete what is no longer in the chart
          selfHeal = true # undo changes made by hand with kubectl
        }
      }
    }
  }

  # Roles must exist before pods start, or the SDK finds no credentials
  depends_on = [
    helm_release.secrets,
    aws_eks_pod_identity_association.pod,
    aws_iam_role_policy.pod,
    aws_lb_listener_rule.service,
  ]
}

# The old Helm install: forget it without uninstalling, Argo CD takes over the pods
removed {
  from = helm_release.backend

  lifecycle {
    destroy = false
  }
}

provider "helm" {
  kubernetes = {
    host                   = data.aws_eks_cluster.main.endpoint
    cluster_ca_certificate = base64decode(data.aws_eks_cluster.main.certificate_authority[0].data)
    exec = {
      api_version = "client.authentication.k8s.io/v1beta1"
      command     = "aws"
      args        = ["eks", "get-token", "--region", var.region, "--cluster-name", data.aws_eks_cluster.main.name]
    }
  }
}
