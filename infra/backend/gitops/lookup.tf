# The EKS cluster (eks layer)
data "aws_eks_cluster" "main" {
  name = var.project
}
