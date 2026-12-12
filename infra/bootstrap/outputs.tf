# Printed after `terraform apply`. You'll paste these into GitHub and into
# infra/frontend/backend.tf in the next steps.

output "state_bucket" {
  value = aws_s3_bucket.tfstate.bucket
}

output "github_actions_role_arn" {
  value = aws_iam_role.github_actions.arn
}

output "region" {
  value = var.region
}
