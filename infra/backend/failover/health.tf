# Is the main region up? Route 53 calls the main load balancer every 10 seconds.
# No healthy product pod = the load balancer answers 503 = unhealthy.

resource "aws_route53_health_check" "primary" {
  type              = "HTTP"
  fqdn              = data.aws_lb.primary.dns_name
  port              = 80
  resource_path     = "/api/${var.watched_service}s/health"
  request_interval  = 10
  failure_threshold = 3

  tags = { Name = "${var.project}-primary-api" }
}

# Alarm on the health check, read by the failover Lambda
resource "aws_cloudwatch_metric_alarm" "primary_down" {
  alarm_name          = "${var.project}-primary-api-down"
  alarm_description   = "Route 53 health check of the main load balancer is failing"
  namespace           = "AWS/Route53" # Route 53 metrics live in us-east-1
  metric_name         = "HealthCheckStatus"
  statistic           = "Minimum"
  period              = 60
  evaluation_periods  = 1
  comparison_operator = "LessThanThreshold"
  threshold           = 1
  treat_missing_data  = "breaching" # no data = down

  dimensions = {
    HealthCheckId = aws_route53_health_check.primary.id
  }
}
