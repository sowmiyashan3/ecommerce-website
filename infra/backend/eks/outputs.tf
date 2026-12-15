output "cluster_name" {
  value = aws_eks_cluster.main.name
}

output "kubeconfig_command" {
  description = "Run this once on your laptop, then kubectl works."
  value       = "aws eks update-kubeconfig --region ${var.region} --name ${aws_eks_cluster.main.name}"
}

output "cluster_security_group_id" {
  description = "The security group Auto Mode nodes and pods use."
  value       = local.cluster_sg_id
}
