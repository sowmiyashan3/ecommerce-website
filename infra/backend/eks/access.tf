# Who may use the cluster (kubectl, helm): cluster admin for
#  - the GitHub Actions role (the deploy workflow installs the Helm chart)
#  - your IAM user, if admin_user_arn is set (kubectl from your laptop)

locals {
  admins = merge(
    { github = "arn:aws:iam::${data.aws_caller_identity.current.account_id}:role/${var.project}-github-actions" },
    var.admin_user_arn == "" ? {} : { you = var.admin_user_arn },
  )
}

resource "aws_eks_access_entry" "admin" {
  for_each      = local.admins
  cluster_name  = aws_eks_cluster.main.name
  principal_arn = each.value
}

resource "aws_eks_access_policy_association" "admin" {
  for_each      = local.admins
  cluster_name  = aws_eks_cluster.main.name
  principal_arn = aws_eks_access_entry.admin[each.key].principal_arn
  policy_arn    = "arn:aws:eks::aws:cluster-access-policy/AmazonEKSClusterAdminPolicy"

  access_scope {
    type = "cluster"
  }
}
