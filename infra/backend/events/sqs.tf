# Why a queue between SNS and each reader?
# If a reader is down (a deploy, a bug), its messages wait in its queue instead of being
# lost, and a slow reader never holds up the others.
#
# Each queue has a dead-letter queue (DLQ): a message that fails 5 times is moved there,
# so one broken message can't block the queue forever. Check the DLQs if emails or stock
# updates go missing.

locals {
  queues = {
    order_emails  = "${var.project}-order-emails"
    stock_updates = "${var.project}-stock-updates"
  }
}

resource "aws_sqs_queue" "dlq" {
  for_each                  = local.queues
  name                      = "${each.value}-dlq"
  message_retention_seconds = 1209600 # 14 days, the maximum, to give you time to look
}

resource "aws_sqs_queue" "order_emails" {
  name                       = local.queues.order_emails
  visibility_timeout_seconds = 60 # must be at least the Lambda timeout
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

# A queue refuses messages from SNS unless its policy allows THIS topic to send.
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
