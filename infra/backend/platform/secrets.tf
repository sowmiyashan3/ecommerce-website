# JWT secret and internal API key, generated and not saved in state.
# Made in the main region only; copied to the standby region (same names).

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
  count       = local.is_primary ? 1 : 0
  name        = "${var.project}/jwt-secret"
  description = "JWT_SECRET shared by all backend services"

  # Delete right away so it can be recreated
  recovery_window_in_days = 0

  # Copy in the standby region
  dynamic "replica" {
    for_each = local.global_on ? [var.dr_region] : []
    content {
      region = replica.value
    }
  }
}

resource "aws_secretsmanager_secret_version" "jwt" {
  count                    = local.is_primary ? 1 : 0
  secret_id                = aws_secretsmanager_secret.jwt[0].id
  secret_string_wo         = ephemeral.random_password.jwt.result
  secret_string_wo_version = var.secrets_version
}

resource "aws_secretsmanager_secret" "internal_api_key" {
  count                   = local.is_primary ? 1 : 0
  name                    = "${var.project}/internal-api-key"
  description             = "INTERNAL_API_KEY for service-to-service /internal/ calls"
  recovery_window_in_days = 0

  dynamic "replica" {
    for_each = local.global_on ? [var.dr_region] : []
    content {
      region = replica.value
    }
  }
}

resource "aws_secretsmanager_secret_version" "internal_api_key" {
  count                    = local.is_primary ? 1 : 0
  secret_id                = aws_secretsmanager_secret.internal_api_key[0].id
  secret_string_wo         = ephemeral.random_password.internal_api_key.result
  secret_string_wo_version = var.secrets_version
}

# Same resources, now with count
moved {
  from = aws_secretsmanager_secret.jwt
  to   = aws_secretsmanager_secret.jwt[0]
}

moved {
  from = aws_secretsmanager_secret_version.jwt
  to   = aws_secretsmanager_secret_version.jwt[0]
}

moved {
  from = aws_secretsmanager_secret.internal_api_key
  to   = aws_secretsmanager_secret.internal_api_key[0]
}

moved {
  from = aws_secretsmanager_secret_version.internal_api_key
  to   = aws_secretsmanager_secret_version.internal_api_key[0]
}
