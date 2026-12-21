# Private bucket for Lambda zips (too big to upload directly)

resource "aws_s3_bucket" "lambda_artifacts" {
  bucket        = "${var.project}-lambda-artifacts-${data.aws_caller_identity.current.account_id}${local.suffix}"
  force_destroy = true # old packages are disposable, so `destroy` may empty it
}

# Lambda copies the code when a version is created, so old zips can go.
resource "aws_s3_bucket_lifecycle_configuration" "lambda_artifacts" {
  bucket = aws_s3_bucket.lambda_artifacts.id

  rule {
    id     = "expire-old-packages"
    status = "Enabled"
    filter {}
    expiration {
      days = 14
    }
  }
}
