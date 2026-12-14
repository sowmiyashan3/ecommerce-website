output "api_url" {
  value = "http://${data.aws_lb.main.dns_name}"
}

output "health_checks" {
  description = "Open these to check each service."
  value       = { for k, s in local.services : k => "http://${data.aws_lb.main.dns_name}${s.path}/health" }
}

output "image_tag" {
  description = "The git commit currently deployed."
  value       = local.image_tag
}

output "payment_health_check" {
  description = "payment-service runs as a Lambda; this calls it through the load balancer."
  value       = "http://${data.aws_lb.main.dns_name}/api/payments/health"
}
