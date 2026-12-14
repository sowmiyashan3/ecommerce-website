# Save values for the services layer and the deploy workflow
resource "aws_ssm_parameter" "url" {
  name  = "/${var.project}/frontend/url"
  type  = "String"
  value = "https://${aws_cloudfront_distribution.site.domain_name}"
}

resource "aws_ssm_parameter" "bucket" {
  name  = "/${var.project}/frontend/bucket"
  type  = "String"
  value = aws_s3_bucket.site.bucket
}

resource "aws_ssm_parameter" "distribution_id" {
  name  = "/${var.project}/frontend/distribution-id"
  type  = "String"
  value = aws_cloudfront_distribution.site.id
}
