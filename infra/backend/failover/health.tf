# Is the main region up? Alarm when the watched service has no healthy pod
# (or CloudWatch has no data, like when the whole region is down).

resource "aws_cloudwatch_metric_alarm" "primary_down" {
  alarm_name          = "${var.project}-primary-api-down"
  alarm_description   = "No healthy ${var.watched_service} pod behind the main load balancer"
  namespace           = "AWS/ApplicationELB"
  metric_name         = "HealthyHostCount"
  statistic           = "Minimum"
  period              = 60
  evaluation_periods  = 2
  datapoints_to_alarm = 2
  comparison_operator = "LessThanThreshold"
  threshold           = 1
  treat_missing_data  = "breaching" # no data = down

  dimensions = {
    LoadBalancer = data.aws_lb.primary.arn_suffix
    TargetGroup  = data.aws_lb_target_group.watched.arn_suffix
  }
}

# Route 53 reads the alarm: alarm = unhealthy
resource "aws_route53_health_check" "primary" {
  type                            = "CLOUDWATCH_METRIC"
  cloudwatch_alarm_name           = aws_cloudwatch_metric_alarm.primary_down.alarm_name
  cloudwatch_alarm_region         = var.region
  insufficient_data_health_status = "Unhealthy"

  tags = { Name = "${var.project}-primary-api" }
}
