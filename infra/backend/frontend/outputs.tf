output "site_url" {
  description = "Your shop. The API is the same address + /api/..."
  value       = local.site_url
}

output "cloudfront_url" {
  description = "The distribution's own address (redirects to site_url when a domain is set)"
  value       = "https://${aws_cloudfront_distribution.site.domain_name}"
}

output "bucket" {
  value = aws_s3_bucket.site.bucket
}

output "distribution_id" {
  value = aws_cloudfront_distribution.site.id
}
