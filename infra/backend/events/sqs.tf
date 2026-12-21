# Each reader gets its own queue, failed messages go to a DLQ

locals {
  queues = {
    order_emails  = "${var.project}-order-emails"
    stock_updates = "${var.project}-stock-updates"
  }
}

resource "aws_sqs_queue" "dlq" {
  for_each                  = local.queues
  name                      = "${each.value}-dlq"
  message_retention_seconds = 1209600 # 14 days, the max
}

resource "aws_sqs_queue" "order_emails" {
  name                       = local.queues.order_emails
  visibility_timeout_seconds = 60 # at least the Lambda timeout
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.dlq["order_emails"].arn
    maxReceiveCount     = 5
  })
}

resource "aws_sqs_queue" "stock_updates" {
  name                       = local.queues.stock_updates
  visibility_timeout_seconds = 60
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.dlq["stock_updates"].arn
    maxReceiveCount     = 5
  })
}

# Let this SNS topic send to the queue
data "aws_iam_policy_document" "allow_topic" {
  for_each = {
    order_emails  = aws_sqs_queue.order_emails.arn
    stock_updates = aws_sqs_queue.stock_updates.arn
  }

  statement {
    actions   = ["sqs:SendMessage"]
    resources = [each.value]

    principals {
      type        = "Service"
      identifiers = ["sns.amazonaws.com"]
    }

    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [aws_sns_topic.order_placed.arn]
    }
  }
}

resource "aws_sqs_queue_policy" "order_emails" {
  queue_url = aws_sqs_queue.order_emails.id
  policy    = data.aws_iam_policy_document.allow_topic["order_emails"].json
}

resource "aws_sqs_queue_policy" "stock_updates" {
  queue_url = aws_sqs_queue.stock_updates.id
  policy    = data.aws_iam_policy_document.allow_topic["stock_updates"].json
}
