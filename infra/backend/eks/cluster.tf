# ---------------------------------------------------------------------------
# The EKS cluster, in Auto Mode.
#
# Auto Mode = AWS runs the parts every cluster needs (node scaling, CoreDNS,
# pod networking, Pod Identity, the load balancer controller). We only bring
# our pods. Nodes appear when pods need room and disappear when they don't.
#
#   Kubernetes API (managed by AWS) ◀── kubectl / helm (your laptop, GitHub)
#        │
#   app subnets (private) ── nodes (EC2, started by Auto Mode) ── our pods
# ---------------------------------------------------------------------------

resource "aws_eks_cluster" "main" {
  name     = var.project
  version  = var.kubernetes_version
  role_arn = aws_iam_role.cluster.arn

  # Auto Mode needs these three switched on together.
  compute_config {
    enabled       = true
    node_pools    = ["general-purpose"] # AWS's ready-made pool: on-demand, sizes picked for us
    node_role_arn = aws_iam_role.node.arn
  }

  kubernetes_network_config {
    elastic_load_balancing {
      enabled = true
    }
  }

  storage_config {
    block_storage {
      enabled = true
    }
  }

  bootstrap_self_managed_addons = false # Auto Mode brings its own

  vpc_config {
    subnet_ids              = data.aws_subnets.app.ids # nodes and pods: private subnets only
    endpoint_private_access = true                     # nodes talk to the API inside the VPC
    endpoint_public_access  = true                     # kubectl from your laptop / GitHub (still needs IAM + an access entry)
  }

  # Who may use kubectl is decided by "access entries" (access.tf), not a
  # ConfigMap. Nobody gets in automatically, not even whoever created it.
  access_config {
    authentication_mode                         = "API"
    bootstrap_cluster_creator_admin_permissions = false
  }

  # Stay on standard support: extended support costs 6x more per hour.
  upgrade_policy {
    support_type = "STANDARD"
  }

  deletion_protection = false # teardown must be able to delete it

  depends_on = [
    aws_iam_role_policy_attachment.cluster,
    aws_iam_role_policy_attachment.node,
  ]
}
