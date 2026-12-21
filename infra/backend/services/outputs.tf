output "api_url" {
  description = "Where to call the API: the CloudFront address once step 7 is applied (the ALB itself only lets CloudFront in)."
  value       = local.public_api_url
}

output "health_checks" {
  description = "Open these to check each service."
  value       = { for k, s in local.services : k => "${local.public_api_url}${s.path}/health" }
}

output "image_tag" {
  description = "Build of the payment Lambda (the pods' tag is in image-tag.yaml on the deploy branch)."
  value       = local.image_tag
}

output "payment_health_check" {
  description = "payment-service runs as a Lambda; this calls it through the load balancer."
  value       = "${local.public_api_url}/api/payments/health"
}

output "cookie_secure" {
  description = "true once the site is behind CloudFront (HTTPS)."
  value       = local.cookie_secure
}
