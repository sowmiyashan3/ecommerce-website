# The "order placed" topic. order-service publishes ONE message here per order and
# SNS copies it to every subscription below (fan-out).
resource "aws_sns_topic" "order_placed" {
  name = "${var.project}-order-placed"
}

# Subscriber 1: the queue the confirmation-email Lambda reads.
resource "aws_sns_topic_subscription" "order_emails" {
  topic_arn = aws_sns_topic.order_placed.arn
  protocol  = "sqs"
  endpoint  = aws_sqs_queue.order_emails.arn
  # Deliver the event JSON as-is, not wrapped in an SNS envelope.
  raw_message_delivery = true
}

# Subscriber 2: the queue product-service reads to lower stock.
resource "aws_sns_topic_subscription" "stock_updates" {
  topic_arn            = aws_sns_topic.order_placed.arn
  protocol             = "sqs"
  endpoint             = aws_sqs_queue.stock_updates.arn
  raw_message_delivery = true
}

# Optional subscriber 3: a plain email to the shop owner for every order.
# AWS sends a "Confirm subscription" email first; nothing arrives until you click it.
resource "aws_sns_topic_subscription" "admin_alert" {
  count     = var.admin_alert_email == "" ? 0 : 1
  topic_arn = aws_sns_topic.order_placed.arn
  protocol  = "email"
  endpoint  = var.admin_alert_email
}
