# Pod logs to CloudWatch Logs (EKS add-on, logs only, kept 7 days)

locals {
  cw_log_groups = toset(["application", "dataplane", "host"])
}

# Log groups made here so they get 7-day retention
resource "aws_cloudwatch_log_group" "eks" {
  for_each = var.cloudwatch_logs ? local.cw_log_groups : toset([])

  name              = "/aws/containerinsights/${local.cluster_name}/${each.key}"
  retention_in_days = var.cloudwatch_log_retention_days
}

# Role for the add-on's pods (Pod Identity)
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

  # Logs only, no Container Insights metrics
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
