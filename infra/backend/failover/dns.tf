# api-origin.<domain>: the main load balancer while healthy, else the standby one.
# CloudFront sends /api/* here (frontend layer).

resource "aws_route53_record" "api_primary" {
  zone_id        = data.aws_route53_zone.site.zone_id
  name           = "api-origin.${var.domain_name}"
  type           = "A"
  set_identifier = "primary"

  failover_routing_policy {
    type = "PRIMARY"
  }

  health_check_id = aws_route53_health_check.primary.id

  alias {
    name                   = data.aws_lb.primary.dns_name
    zone_id                = data.aws_lb.primary.zone_id
    evaluate_target_health = false # the health check above decides
  }
}

resource "aws_route53_record" "api_standby" {
  zone_id        = data.aws_route53_zone.site.zone_id
  name           = "api-origin.${var.domain_name}"
  type           = "A"
  set_identifier = "standby"

  failover_routing_policy {
    type = "SECONDARY"
  }

  alias {
    name                   = data.aws_lb.standby.dns_name
    zone_id                = data.aws_lb.standby.zone_id
    evaluate_target_health = false
  }
}
