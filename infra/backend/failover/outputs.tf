output "api_origin" {
  description = "CloudFront's API origin: the main load balancer, or the standby one when the main is down."
  value       = "api-origin.${var.domain_name}"
}

output "health_check_id" {
  value = aws_route53_health_check.primary.id
}

output "failover_logs" {
  description = "What the failover Lambda did, minute by minute."
  value       = "aws logs tail /aws/lambda/${local.failover_name} --region ${var.dr_region} --follow"
}
