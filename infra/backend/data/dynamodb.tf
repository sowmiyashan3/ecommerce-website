# OrderStatus table, keeps the status history of each order.
# Made in the main region; with dr_region set it becomes a global table
# (a copy in the standby region that both regions can write).

resource "aws_dynamodb_table" "order_status" {
  count        = local.is_primary ? 1 : 0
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

  # Global tables need a stream
  stream_enabled   = local.global_on
  stream_view_type = local.global_on ? "NEW_AND_OLD_IMAGES" : null

  dynamic "replica" {
    for_each = local.global_on ? [var.dr_region] : []
    content {
      region_name = replica.value
    }
  }

  deletion_protection_enabled = false # true in production

  tags = { Name = "OrderStatus" }
}

moved {
  from = aws_dynamodb_table.order_status
  to   = aws_dynamodb_table.order_status[0]
}
