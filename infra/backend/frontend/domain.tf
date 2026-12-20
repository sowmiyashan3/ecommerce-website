# Custom domain, only when site_domain (DOMAIN_NAME) is set

locals {
  use_domain = var.site_domain != ""
  # main domain + www
  site_names = local.use_domain ? [var.site_domain, "www.${var.site_domain}"] : []
  site_url   = local.use_domain ? "https://${var.site_domain}" : "https://${aws_cloudfront_distribution.site.domain_name}"
}

# The hosted zone made by the dns layer
data "aws_route53_zone" "site" {
  count        = local.use_domain ? 1 : 0
  name         = var.site_domain
  private_zone = false
}

# Free certificate for the domain + www (CloudFront needs us-east-1)
resource "aws_acm_certificate" "site" {
  count                     = local.use_domain ? 1 : 0
  region                    = "us-east-1"
  domain_name               = var.site_domain
  subject_alternative_names = ["www.${var.site_domain}"]
  validation_method         = "DNS"

  lifecycle {
    create_before_destroy = true
  }

  tags = { Name = "${var.project}-site" }
}

# DNS records that prove we own the domain
locals {
  validation = local.use_domain ? {
    for o in aws_acm_certificate.site[0].domain_validation_options : o.domain_name => o
  } : {}
}

resource "aws_route53_record" "cert_validation" {
  for_each = toset(local.site_names)

  zone_id         = data.aws_route53_zone.site[0].zone_id
  name            = local.validation[each.key].resource_record_name
  type            = local.validation[each.key].resource_record_type
  records         = [local.validation[each.key].resource_record_value]
  ttl             = 300
  allow_overwrite = true
}

# Wait until the certificate is issued
resource "aws_acm_certificate_validation" "site" {
  count                   = local.use_domain ? 1 : 0
  region                  = "us-east-1"
  certificate_arn         = aws_acm_certificate.site[0].arn
  validation_record_fqdns = [for r in aws_route53_record.cert_validation : r.fqdn]

  timeouts {
    create = "30m"
  }
}

# Domain and www -> CloudFront (A = IPv4, AAAA = IPv6)
resource "aws_route53_record" "site" {
  for_each = {
    for pair in setproduct(local.site_names, ["A", "AAAA"]) : "${pair[0]} ${pair[1]}" => {
      name = pair[0]
      type = pair[1]
    }
  }

  zone_id = data.aws_route53_zone.site[0].zone_id
  name    = each.value.name
  type    = each.value.type

  alias {
    name                   = aws_cloudfront_distribution.site.domain_name
    zone_id                = aws_cloudfront_distribution.site.hosted_zone_id
    evaluate_target_health = false
  }
}
