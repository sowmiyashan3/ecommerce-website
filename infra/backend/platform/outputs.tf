output "api_url" {
  description = "The backend's address. Until step 4 every path answers 404."
  value       = "http://${aws_lb.main.dns_name}"
}

output "ecr_repository" {
  description = "Where GitHub Actions will push images, tagged <service>-<git sha>."
  value       = aws_ecr_repository.backend.repository_url
}

output "ecs_cluster" {
  value = aws_ecs_cluster.main.name
}

output "service_discovery_namespace" {
  value = aws_service_discovery_private_dns_namespace.main.name
}

output "lambda_artifacts_bucket" {
  description = "Where the deploy workflow uploads Lambda zips."
  value       = aws_s3_bucket.lambda_artifacts.bucket
}
