# JWT secret and internal API key, generated and not saved in state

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

  # Delete right away so it can be recreated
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
