# What the backend services will need when they run on ECS. Nothing uses this policy yet:
# when the backend is deployed, attach it to the ECS task roles of order-service and
# product-service (or split it in two, one per service).
data "aws_iam_policy_document" "backend" {
  statement {
    sid       = "OrderServicePublishes"
    actions   = ["sns:Publish"]
    resources = [aws_sns_topic.order_placed.arn]
  }
  statement {
    sid       = "ProductServiceReadsStockUpdates"
    actions   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes"]
    resources = [aws_sqs_queue.stock_updates.arn]
  }
}

resource "aws_iam_policy" "backend" {
  name        = "${var.project}-order-events"
  description = "Lets order-service publish order-placed events and product-service read stock updates."
  policy      = data.aws_iam_policy_document.backend.json
}
