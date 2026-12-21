output "api_url" {
  description = "The load balancer's address (only CloudFront may call it)."
  value       = "http://${aws_lb.main.dns_name}"
}

output "ecr_repository" {
  description = "Where GitHub Actions will push images, tagged <service>-<git sha>."
  value       = aws_ecr_repository.backend.repository_url
}

output "lambda_artifacts_bucket" {
  description = "Where the deploy workflow uploads Lambda zips."
  value       = aws_s3_bucket.lambda_artifacts.bucket
}
