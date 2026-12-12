# ---------------------------------------------------------------------------
# 1. The S3 bucket that stores Terraform state for the other stacks.
#
# "State" is Terraform's memory: a JSON file mapping each resource in your code
# to the real thing in AWS (e.g. aws_instance.web -> i-0abc123). Keeping it in
# S3 instead of on your laptop means GitHub Actions and you see the same state.
# ---------------------------------------------------------------------------

# Looks up your 12-digit account id, so the bucket name is globally unique.
data "aws_caller_identity" "current" {}

resource "aws_s3_bucket" "tfstate" {
  bucket = "${var.project}-tfstate-${data.aws_caller_identity.current.account_id}"

  # Safety net: `terraform destroy` refuses to delete this bucket.
  lifecycle {
    prevent_destroy = true
  }
}

# Versioning keeps every old copy of the state, so a bad apply can be undone.
resource "aws_s3_bucket_versioning" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id
  versioning_configuration {
    status = "Enabled"
  }
}

# State can contain secrets, so encrypt it at rest...
resource "aws_s3_bucket_server_side_encryption_configuration" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id
  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

# ...and make sure it can never be made public.
resource "aws_s3_bucket_public_access_block" "tfstate" {
  bucket                  = aws_s3_bucket.tfstate.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}
