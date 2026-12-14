# ---------------------------------------------------------------------------
# DynamoDB OrderStatus: order-service writes one row every time an order's
# status changes (PLACED, PAID, SHIPPED...), giving a history per order.
# The current status still lives in MySQL; this is the audit trail.
#
#   orderId (partition key)  eventTime (sort key)      status   userId   source
#   ORDER#42                 2026-12-14T10:00:01Z      PLACED   USER#7   checkout
#   ORDER#42                 2026-12-14T10:00:05Z      PAID     USER#7   payment
#
# "Give me all rows for ORDER#42, oldest first" is a single fast query.
# The table name and key names must match OrderStatusHistory.java.
# ---------------------------------------------------------------------------

resource "aws_dynamodb_table" "order_status" {
  name         = "OrderStatus"     # order-service's default ORDER_STATUS_TABLE
  billing_mode = "PAY_PER_REQUEST" # pay per read/write, nothing when idle
  hash_key     = "orderId"
  range_key    = "eventTime"

  # Only key columns are declared. Other columns (status, userId, source)
  # can be anything: DynamoDB has no fixed schema beyond the keys.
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
