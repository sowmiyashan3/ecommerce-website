# ---------------------------------------------------------------------------
# AWS access for the services that use it (step 5). Everything else keeps
# AWS_ENABLED=false.
#
#   order-service   publishes "order placed" to SNS, writes status history
#                   to DynamoDB OrderStatus
#   product-service reads the stock-updates SQS queue and lowers stock
#
# The topic and queue come from infra/backend/events, the table from
# infra/backend/data. Apply those first.
# ---------------------------------------------------------------------------

data "aws_sns_topic" "order_placed" {
  name = "${var.project}-order-placed"
}

data "aws_sqs_queue" "stock_updates" {
  name = "${var.project}-stock-updates"
}

data "aws_dynamodb_table" "order_status" {
  name = "OrderStatus"
}

locals {
  # Extra environment variables, merged over the defaults in ecs_service.tf.
  aws_env = {
    order-service = {
      AWS_ENABLED            = "true"
      ORDER_PLACED_TOPIC_ARN = data.aws_sns_topic.order_placed.arn
      ORDER_STATUS_TABLE     = data.aws_dynamodb_table.order_status.name
    }
    product-service = {
      AWS_ENABLED             = "true"
      STOCK_UPDATES_QUEUE_URL = data.aws_sqs_queue.stock_updates.url
    }
  }
}

# What each one's code may do: exactly these actions on exactly these resources.
data "aws_iam_policy_document" "order_service" {
  statement {
    sid       = "PublishOrderPlaced"
    actions   = ["sns:Publish"]
    resources = [data.aws_sns_topic.order_placed.arn]
  }
  statement {
    sid       = "WriteStatusHistory"
    actions   = ["dynamodb:PutItem"]
    resources = [data.aws_dynamodb_table.order_status.arn]
  }
}

data "aws_iam_policy_document" "product_service" {
  statement {
    sid       = "ReadStockUpdates"
    actions   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes"]
    resources = [data.aws_sqs_queue.stock_updates.arn]
  }
}

resource "aws_iam_role_policy" "order_service_aws" {
  name   = "aws-access"
  role   = aws_iam_role.task["order-service"].id
  policy = data.aws_iam_policy_document.order_service.json
}

resource "aws_iam_role_policy" "product_service_aws" {
  name   = "aws-access"
  role   = aws_iam_role.task["product-service"].id
  policy = data.aws_iam_policy_document.product_service.json
}
