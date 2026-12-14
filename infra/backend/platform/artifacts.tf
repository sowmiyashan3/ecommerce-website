# ---------------------------------------------------------------------------
# A private bucket for Lambda code packages (step 5b).
#
# payment-service's Lambda zip is ~70 MB. Lambda only accepts direct uploads up to
# 50 MB, so the deploy workflow puts it here and Lambda reads it from S3:
#   s3://ecommerce-lambda-artifacts-<account>/payment-service/<git sha>.zip
#
# New S3 buckets are private and encrypted by default.
# ---------------------------------------------------------------------------

resource "aws_s3_bucket" "lambda_artifacts" {
  bucket        = "${var.project}-lambda-artifacts-${data.aws_caller_identity.current.account_id}"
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
