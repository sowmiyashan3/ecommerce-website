# Later layers find these by name

output "aurora_endpoint" {
  description = "Writer endpoint the services connect to (only reachable from inside the VPC)."
  value       = aws_rds_cluster.aurora.endpoint
}

output "aurora_version" {
  value = aws_rds_cluster.aurora.engine_version_actual
}

output "aurora_supports_global" {
  description = "Whether this version can become an Aurora Global Database."
  value       = data.aws_rds_engine_version.aurora.supports_global_databases
}

output "db_secret_arn" {
  description = "Secrets Manager secret holding the username and password."
  value       = aws_secretsmanager_secret.db.arn
}

output "order_status_table" {
  value = aws_dynamodb_table.order_status.name
}
