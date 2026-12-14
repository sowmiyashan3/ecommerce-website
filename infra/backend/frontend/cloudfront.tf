# ---------------------------------------------------------------------------
#                       ┌─▶ /api/*   ─▶ ALB (HTTP, CloudFront-only firewall)
#  Browser ──HTTPS──▶ CloudFront
#                       └─▶ anything else ─▶ S3 bucket (private, via OAC)
#
# One address for both, so the React app calls /api/... on the same origin:
# no CORS trouble, and the login cookie stays first-party (SameSite=Strict).
# HTTPS comes free with the *.cloudfront.net address (no domain needed).
# ---------------------------------------------------------------------------

# Origin Access Control: CloudFront signs its S3 requests, the bucket policy
# trusts only those signatures.
resource "aws_cloudfront_origin_access_control" "site" {
  name                              = "${var.project}-frontend"
  description                       = "CloudFront reads the frontend bucket"
  origin_access_control_origin_type = "s3"
  signing_behavior                  = "always"
  signing_protocol                  = "sigv4"
}

resource "aws_cloudfront_function" "spa" {
  name    = "${var.project}-spa-rewrite"
  runtime = "cloudfront-js-2.0"
  comment = "React Router: send index.html for page URLs"
  publish = true
  code    = file("${path.module}/spa-rewrite.js")
}

resource "aws_cloudfront_distribution" "site" {
  enabled             = true
  comment             = "T-mart: React app + /api to the backend"
  default_root_object = "index.html"
  price_class         = var.price_class
  http_version        = "http2and3"
  is_ipv6_enabled     = true
  wait_for_deployment = true # apply finishes when the site really works (~5 min)

  origin {
    origin_id                = "s3-site"
    domain_name              = aws_s3_bucket.site.bucket_regional_domain_name
    origin_access_control_id = aws_cloudfront_origin_access_control.site.id
  }

  origin {
    origin_id   = "alb-api"
    domain_name = data.aws_lb.main.dns_name

    custom_origin_config {
      http_port              = 80
      https_port             = 443
      origin_protocol_policy = "http-only" # the ALB has no certificate (no domain)
      origin_ssl_protocols   = ["TLSv1.2"]
      origin_read_timeout    = 60 # the chatbot can take a while (max without a quota raise)
    }
  }

  # Everything that isn't /api/*: the React app from S3, cached at the edge.
  default_cache_behavior {
    target_origin_id       = "s3-site"
    viewer_protocol_policy = "redirect-to-https"
    allowed_methods        = ["GET", "HEAD", "OPTIONS"]
    cached_methods         = ["GET", "HEAD"]
    compress               = true
    cache_policy_id        = data.aws_cloudfront_cache_policy.optimized.id

    function_association {
      event_type   = "viewer-request"
      function_arn = aws_cloudfront_function.spa.arn
    }
  }

  # The API: every method, nothing cached, cookies and headers passed through.
  ordered_cache_behavior {
    path_pattern             = "/api/*"
    target_origin_id         = "alb-api"
    viewer_protocol_policy   = "redirect-to-https"
    allowed_methods          = ["GET", "HEAD", "OPTIONS", "PUT", "POST", "PATCH", "DELETE"]
    cached_methods           = ["GET", "HEAD"]
    compress                 = true
    cache_policy_id          = data.aws_cloudfront_cache_policy.disabled.id
    origin_request_policy_id = data.aws_cloudfront_origin_request_policy.all_viewer_except_host.id
  }

  restrictions {
    geo_restriction {
      restriction_type = "none"
    }
  }

  viewer_certificate {
    cloudfront_default_certificate = true # https://dxxxx.cloudfront.net
  }

  tags = { Name = "${var.project}-frontend" }
}
