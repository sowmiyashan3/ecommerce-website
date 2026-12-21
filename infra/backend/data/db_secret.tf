# Database login in Secrets Manager: {"username": ..., "password": ...}
# The password is made during the run and never saved in state.
# Made in the main region only; copied to the standby region (same name).

ephemeral "random_password" "db" {
  length  = 32
  special = false # safe in JDBC URLs and shells
}

resource "aws_secretsmanager_secret" "db" {
  count       = local.is_primary ? 1 : 0
  name        = "${var.project}/db-credentials"
  description = "Aurora MySQL admin login used by all backend services"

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

resource "aws_secretsmanager_secret_version" "db" {
  count     = local.is_primary ? 1 : 0
  secret_id = aws_secretsmanager_secret.db[0].id
  secret_string_wo = jsonencode({
    username = var.db_username
    password = ephemeral.random_password.db.result
  })
  secret_string_wo_version = var.db_password_version
}

# Same resources, now with count
moved {
  from = aws_secretsmanager_secret.db
  to   = aws_secretsmanager_secret.db[0]
}

moved {
  from = aws_secretsmanager_secret_version.db
  to   = aws_secretsmanager_secret_version.db[0]
}
