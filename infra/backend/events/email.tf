# Order confirmation emails: SQS queue -> Lambda -> Amazon SES -> the customer.
#
# Why not just an SNS "email" subscription? That sends the raw JSON to ONE fixed address
# (fine for the admin alert in sns.tf), but a confirmation must go to each customer with
# a readable message, so a small Lambda formats it and sends it with SES.

# SES only sends from addresses (or domains) you have proved you own.
resource "aws_sesv2_email_identity" "sender" {
  email_identity = var.sender_email
}

data "archive_file" "order_email" {
  type        = "zip"
  source_file = "${path.module}/lambda/order_email.py"
  output_path = "${path.module}/build/order_email.zip"
}

data "aws_iam_policy_document" "lambda_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

# Name starts with "ecommerce-": the only IAM roles the GitHub role may manage.
resource "aws_iam_role" "order_email" {
  name               = "${var.project}-order-email-lambda"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

data "aws_iam_policy_document" "order_email" {
  statement {
    sid       = "ReadTheQueue"
    actions   = ["sqs:ReceiveMessage", "sqs:DeleteMessage", "sqs:GetQueueAttributes"]
    resources = [aws_sqs_queue.order_emails.arn]
  }
  statement {
    sid       = "SendEmail"
    actions   = ["ses:SendEmail"]
    resources = ["*"] # SES also checks the identity, so only verified senders work
  }
  statement {
    sid       = "WriteLogs"
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.order_email.arn}:*"]
  }
}

resource "aws_iam_role_policy" "order_email" {
  name   = "order-email"
  role   = aws_iam_role.order_email.id
  policy = data.aws_iam_policy_document.order_email.json
}

resource "aws_cloudwatch_log_group" "order_email" {
  name              = "/aws/lambda/${var.project}-order-email"
  retention_in_days = 14
}

resource "aws_lambda_function" "order_email" {
  function_name    = "${var.project}-order-email"
  role             = aws_iam_role.order_email.arn
  runtime          = "python3.13"
  handler          = "order_email.handler"
  filename         = data.archive_file.order_email.output_path
  source_code_hash = data.archive_file.order_email.output_base64sha256
  timeout          = 30
  memory_size      = 128

  environment {
    variables = {
      SENDER_EMAIL = var.sender_email
      SHOP_NAME    = "T-mart"
    }
  }

  depends_on = [aws_cloudwatch_log_group.order_email, aws_iam_role_policy.order_email]
}

# Lambda polls the queue for us and calls the function with up to 10 messages at a time.
resource "aws_lambda_event_source_mapping" "order_email" {
  event_source_arn = aws_sqs_queue.order_emails.arn
  function_name    = aws_lambda_function.order_email.arn
  batch_size       = 10
  # Only the messages that failed go back to the queue, not the whole batch.
  function_response_types = ["ReportBatchItemFailures"]
}
