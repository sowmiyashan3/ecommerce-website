# Later layers find these by name

output "aurora_endpoint" {
  description = "This region's cluster endpoint (only reachable from inside the VPC)."
  value       = aws_rds_cluster.aurora.endpoint
}

output "global_writer_endpoint" {
  description = "Always points at the current writer, in whichever region. Services use it when there is a standby."
  value       = local.global_on ? (local.is_primary ? aws_rds_global_cluster.main[0].endpoint : data.aws_rds_global_cluster.main[0].endpoint) : null
}

output "aurora_version" {
  value = aws_rds_cluster.aurora.engine_version_actual
}

output "aurora_supports_global" {
  description = "Whether this version can become an Aurora Global Database."
  value       = data.aws_rds_engine_version.aurora.supports_global_databases
}

output "db_secret_arn" {
  description = "Secrets Manager secret holding the username and password (main region)."
  value       = one(aws_secretsmanager_secret.db[*].arn)
}

output "order_status_table" {
  value = "OrderStatus"
}
