# OrderStatus table, keeps the status history of each order

resource "aws_dynamodb_table" "order_status" {
  name         = "OrderStatus"     # order-service's default ORDER_STATUS_TABLE
  billing_mode = "PAY_PER_REQUEST" # pay per request
  hash_key     = "orderId"
  range_key    = "eventTime"

  # Only the keys need to be declared
  attribute {
    name = "orderId"
    type = "S"
  }

  attribute {
    name = "eventTime"
    type = "S"
  }

  server_side_encryption {
    enabled = true
  }

  deletion_protection_enabled = false # true in production

  tags = { Name = "OrderStatus" }
}
