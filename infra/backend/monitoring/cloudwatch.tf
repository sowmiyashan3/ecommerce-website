# ---------------------------------------------------------------------------
# CloudWatch Logs: every pod's output, kept 7 days.
#
# The EKS add-on "amazon-cloudwatch-observability" runs Fluent Bit on each
# node (namespace amazon-cloudwatch). It reads the container log files and
# ships them to CloudWatch Logs. Metrics (Container Insights) and Application
# Signals are switched OFF: logs only, the cheap part.
#
#   /aws/containerinsights/ecommerce/application   your pods (and the agents)
#   /aws/containerinsights/ecommerce/dataplane     kubelet / container runtime
#   /aws/containerinsights/ecommerce/host          node OS logs
#
# Price: $0.50 per GB ingested + $0.03 per GB-month stored; the first 5 GB
# a month are free. A few days of this app stays well inside that.
# ---------------------------------------------------------------------------

locals {
  cw_log_groups = toset(["application", "dataplane", "host"])
}

# Made here (not by Fluent Bit) so they get a 7-day retention instead of
# "never expire", and so `destroy` removes them.
resource "aws_cloudwatch_log_group" "eks" {
  for_each = var.cloudwatch_logs ? local.cw_log_groups : toset([])

  name              = "/aws/containerinsights/${local.cluster_name}/${each.key}"
  retention_in_days = var.cloudwatch_log_retention_days
}

# IAM role for the add-on's pods, handed over with Pod Identity (same as
# order/product/chat). AWS's managed policy: write logs and metrics.
resource "aws_iam_role" "cloudwatch" {
  count = var.cloudwatch_logs ? 1 : 0

  name = "${var.project}-cloudwatch-agent"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "pods.eks.amazonaws.com" }
      Action    = ["sts:AssumeRole", "sts:TagSession"]
    }]
  })
}

resource "aws_iam_role_policy_attachment" "cloudwatch" {
  count = var.cloudwatch_logs ? 1 : 0

  role       = aws_iam_role.cloudwatch[0].name
  policy_arn = "arn:aws:iam::aws:policy/CloudWatchAgentServerPolicy"
}

data "aws_eks_addon_version" "cloudwatch" {
  addon_name         = "amazon-cloudwatch-observability"
  kubernetes_version = data.aws_eks_cluster.main.version
  most_recent        = true
}

resource "aws_eks_addon" "cloudwatch" {
  count = var.cloudwatch_logs ? 1 : 0

  cluster_name  = local.cluster_name
  addon_name    = "amazon-cloudwatch-observability"
  addon_version = data.aws_eks_addon_version.cloudwatch.version

  # Logs only: no Container Insights metrics, no Application Signals.
  configuration_values = jsonencode({
    containerLogs      = { enabled = true }
    containerInsights  = { enabled = false }
    applicationSignals = { enabled = false }
  })

  pod_identity_association {
    service_account = "cloudwatch-agent"
    role_arn        = aws_iam_role.cloudwatch[0].arn
  }

  resolve_conflicts_on_create = "OVERWRITE"
  resolve_conflicts_on_update = "OVERWRITE"

  depends_on = [
    aws_cloudwatch_log_group.eks,
    aws_iam_role_policy_attachment.cloudwatch,
  ]
}
