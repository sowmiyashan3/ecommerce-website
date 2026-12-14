# Later layers find these by name (identifier "ecommerce-mysql", table
# "OrderStatus"), so you don't need to copy them anywhere.

output "mysql_endpoint" {
  description = "Host the services connect to (only reachable from inside the VPC)."
  value       = aws_db_instance.mysql.address
}

output "mysql_port" {
  value = aws_db_instance.mysql.port
}

output "mysql_secret_arn" {
  description = "Secrets Manager secret holding the username and password."
  value       = aws_db_instance.mysql.master_user_secret[0].secret_arn
}

output "order_status_table" {
  value = aws_dynamodb_table.order_status.name
}
