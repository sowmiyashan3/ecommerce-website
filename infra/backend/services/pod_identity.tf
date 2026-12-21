locals {
  # Chatbot model, can be overridden with the BEDROCK_MODEL_ID repo variable
  bedrock_model_id = coalesce(var.bedrock_model_id, "us.anthropic.claude-sonnet-4-6")
}

# ---------------------------------------------------------------------------
# AWS permissions for order, product and chat pods, via EKS Pod Identity:
#   IAM role ecommerce-<svc>-pod  <-- association -->  ServiceAccount <svc>
# The AWS SDK in the pod picks up the role's credentials by itself; no keys.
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
  # Extra environment variables for these services (kubernetes.tf).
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

# Only these actions on these resources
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

# chat-service can call this one model (any US region)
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

locals {
  pod_policies = {
    order-service   = data.aws_iam_policy_document.order_service.json
    product-service = data.aws_iam_policy_document.product_service.json
    chat-service    = data.aws_iam_policy_document.chat_service.json
  }
}

data "aws_iam_policy_document" "pod_assume" {
  statement {
    actions = ["sts:AssumeRole", "sts:TagSession"]
    principals {
      type        = "Service"
      identifiers = ["pods.eks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "pod" {
  for_each           = local.pod_policies
  name               = "${var.project}-${each.key}-pod${local.suffix}"
  assume_role_policy = data.aws_iam_policy_document.pod_assume.json
}

resource "aws_iam_role_policy" "pod" {
  for_each = local.pod_policies
  name     = "aws-access"
  role     = aws_iam_role.pod[each.key].id
  policy   = each.value
}

# "Pods using ServiceAccount <svc> in namespace ecommerce get this role."
resource "aws_eks_pod_identity_association" "pod" {
  for_each        = local.pod_policies
  cluster_name    = data.aws_eks_cluster.main.name
  namespace       = local.namespace
  service_account = each.key
  role_arn        = aws_iam_role.pod[each.key].arn
}
