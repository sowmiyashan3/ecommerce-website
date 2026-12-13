output "order_placed_topic_arn" {
  description = "Set as ORDER_PLACED_TOPIC_ARN on order-service."
  value       = aws_sns_topic.order_placed.arn
}

output "stock_updates_queue_url" {
  description = "Set as STOCK_UPDATES_QUEUE_URL on product-service."
  value       = aws_sqs_queue.stock_updates.url
}

output "order_emails_queue_url" {
  description = "Read by the order-email Lambda. Useful for testing with aws sqs send-message."
  value       = aws_sqs_queue.order_emails.url
}

output "backend_policy_arn" {
  description = "Attach to the order-service and product-service ECS task roles later."
  value       = aws_iam_policy.backend.arn
}
