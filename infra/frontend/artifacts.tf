# ---------------------------------------------------------------------------
# Step 4: a private "parcel locker" for builds.
#
# GitHub can't copy files straight onto the server (no SSH, remember?). So:
#   1. GitHub uploads build.tar.gz to this bucket.
#   2. GitHub asks Systems Manager to run a short script on the server.
#   3. The server downloads the file from the bucket and swaps it in.
# ---------------------------------------------------------------------------

data "aws_caller_identity" "current" {}

resource "aws_s3_bucket" "artifacts" {
  bucket        = "${var.project}-artifacts-${data.aws_caller_identity.current.account_id}"
  force_destroy = true # old builds are disposable, so `destroy` may empty it
}

resource "aws_s3_bucket_public_access_block" "artifacts" {
  bucket                  = aws_s3_bucket.artifacts.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

# Delete builds after 30 days so the bucket doesn't grow forever.
resource "aws_s3_bucket_lifecycle_configuration" "artifacts" {
  bucket = aws_s3_bucket.artifacts.id

  rule {
    id     = "expire-old-builds"
    status = "Enabled"
    filter {}
    expiration {
      days = 30
    }
  }
}

# The server may READ builds from the bucket, and nothing else.
data "aws_iam_policy_document" "read_artifacts" {
  statement {
    actions   = ["s3:GetObject"]
    resources = ["${aws_s3_bucket.artifacts.arn}/frontend/*"]
  }
}

resource "aws_iam_role_policy" "read_artifacts" {
  name   = "read-frontend-builds"
  role   = aws_iam_role.web.id
  policy = data.aws_iam_policy_document.read_artifacts.json
}
