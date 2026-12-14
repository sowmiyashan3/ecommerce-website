locals {
  # The one place the chatbot's model is chosen. To switch models, set the GitHub
  # repository variable BEDROCK_MODEL_ID (no code change), or change this default.
  bedrock_model_id = coalesce(var.bedrock_model_id, "us.anthropic.claude-sonnet-4-6")
}

# ---------------------------------------------------------------------------
# AWS access for the services that use it (step 5). Everything else keeps
# AWS_ENABLED=false.
#
#   order-service   publishes "order placed" to SNS, writes status history
#                   to DynamoDB OrderStatus
#   product-service reads the stock-updates SQS queue and lowers stock
#   chat-service    calls Claude on Amazon Bedrock (step 6)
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
    chat-service = {
      BEDROCK_MODEL_ID = local.bedrock_model_id
      BEDROCK_EFFORT   = var.bedrock_effort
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

# chat-service: call ONE model through its cross-region inference profile.
#
# "us.anthropic.claude-..." is an inference profile: Bedrock may run the request
# in any of several US regions, whichever has capacity. So the permission needs
# both the profile (in our region) and the model itself in every region the
# profile can route to (hence the * for region).
data "aws_iam_policy_document" "chat_service" {
  statement {
    sid     = "InvokeClaude"
    actions = ["bedrock:InvokeModel", "bedrock:InvokeModelWithResponseStream"]
    resources = [
      "arn:aws:bedrock:${var.region}:${data.aws_caller_identity.current.account_id}:inference-profile/${local.bedrock_model_id}",
      "arn:aws:bedrock:*::foundation-model/${replace(local.bedrock_model_id, "/^(us|eu|apac|global)\\./", "")}*",
    ]
  }
}

resource "aws_iam_role_policy" "chat_service_aws" {
  name   = "aws-access"
  role   = aws_iam_role.task["chat-service"].id
  policy = data.aws_iam_policy_document.chat_service.json
}
