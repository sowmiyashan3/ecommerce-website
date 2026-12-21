# Found by name, like every other layer.

data "aws_caller_identity" "current" {}

data "aws_lb" "main" {
  name = "${var.project}-alb"
}

locals {
  # With a standby region: the failover record, else the load balancer itself
  api_origin = var.dr_region != "" && var.domain_name != "" ? "api-origin.${var.domain_name}" : data.aws_lb.main.dns_name
}

# AWS's ready-made CloudFront policies (same in every account).
data "aws_cloudfront_cache_policy" "optimized" {
  name = "Managed-CachingOptimized" # cache static files at the edge
}

data "aws_cloudfront_cache_policy" "disabled" {
  name = "Managed-CachingDisabled" # never cache API answers
}

data "aws_cloudfront_origin_request_policy" "all_viewer_except_host" {
  # Pass cookies, query strings and headers but not Host
  name = "Managed-AllViewerExceptHostHeader"
}
