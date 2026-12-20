# Database login in Secrets Manager: {"username": ..., "password": ...}
# The password is made during the run and never saved in state.

ephemeral "random_password" "db" {
  length  = 32
  special = false # safe in JDBC URLs and shells
}

resource "aws_secretsmanager_secret" "db" {
  name        = "${var.project}/db-credentials"
  description = "Aurora MySQL admin login used by all backend services"

  # Delete right away so it can be recreated
  recovery_window_in_days = 0
}

resource "aws_secretsmanager_secret_version" "db" {
  secret_id = aws_secretsmanager_secret.db.id
  secret_string_wo = jsonencode({
    username = var.db_username
    password = ephemeral.random_password.db.result
  })
  secret_string_wo_version = var.db_password_version
}
