# ---------------------------------------------------------------------------
# The two shared secrets every service needs (see backend/.env.example):
#   JWT_SECRET        signs and checks login tokens. Same value in every service.
#   INTERNAL_API_KEY  protects the /internal/ endpoints services call on each other.
#
# Terraform generates random values and sends them straight to Secrets Manager
# using "write-only" arguments (_wo): the values are NOT stored in the
# Terraform state file, the plan, or GitHub logs. Nobody needs to see them;
# ECS hands them to the containers as environment variables (step 4).
# ---------------------------------------------------------------------------

# "ephemeral" = generated during the run and then forgotten, never saved.
ephemeral "random_password" "jwt" {
  length  = 64
  special = false
}

ephemeral "random_password" "internal_api_key" {
  length  = 48
  special = false
}

resource "aws_secretsmanager_secret" "jwt" {
  name        = "${var.project}/jwt-secret"
  description = "JWT_SECRET shared by all backend services"

  # Normally a deleted secret waits 7-30 days before it's really gone (and its
  # name stays taken). 0 = delete immediately, so destroy + re-create works.
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "jwt" {
  secret_id                = aws_secretsmanager_secret.jwt.id
  secret_string_wo         = ephemeral.random_password.jwt.result
  secret_string_wo_version = var.secrets_version
}

resource "aws_secretsmanager_secret" "internal_api_key" {
  name                    = "${var.project}/internal-api-key"
  description             = "INTERNAL_API_KEY for service-to-service /internal/ calls"
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "internal_api_key" {
  secret_id                = aws_secretsmanager_secret.internal_api_key.id
  secret_string_wo         = ephemeral.random_password.internal_api_key.result
  secret_string_wo_version = var.secrets_version
}
