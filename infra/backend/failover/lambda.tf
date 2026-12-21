# Lambda in the standby region, runs every minute: if the main region is down,
# move the database writer to the standby region.

locals {
  failover_name = "${var.project}-db-failover"
}

data "archive_file" "failover" {
  type        = "zip"
  source_file = "${path.module}/lambda/db_failover.py"
  output_path = "${path.module}/build/db_failover.zip"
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

resource "aws_iam_role" "failover" {
  name               = "${local.failover_name}-lambda"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

data "aws_iam_policy_document" "failover" {
  statement {
    sid       = "ReadAlarm"
    actions   = ["cloudwatch:DescribeAlarms"]
    resources = ["*"]
  }
  statement {
    sid = "MoveWriter"
    actions = [
      "rds:DescribeGlobalClusters",
      "rds:SwitchoverGlobalCluster",
      "rds:FailoverGlobalCluster",
    ]
    resources = ["*"]
  }
  statement {
    sid       = "WriteLogs"
    actions   = ["logs:CreateLogStream", "logs:PutLogEvents"]
    resources = ["${aws_cloudwatch_log_group.failover.arn}:*"]
  }
}

resource "aws_iam_role_policy" "failover" {
  name   = "db-failover"
  role   = aws_iam_role.failover.id
  policy = data.aws_iam_policy_document.failover.json
}

resource "aws_cloudwatch_log_group" "failover" {
  region            = var.dr_region
  name              = "/aws/lambda/${local.failover_name}"
  retention_in_days = 7
}

resource "aws_lambda_function" "failover" {
  region           = var.dr_region
  function_name    = local.failover_name
  role             = aws_iam_role.failover.arn
  runtime          = "python3.13"
  handler          = "db_failover.handler"
  filename         = data.archive_file.failover.output_path
  source_code_hash = data.archive_file.failover.output_base64sha256
  timeout          = 60
  memory_size      = 128

  environment {
    variables = {
      ALARM_NAME     = aws_cloudwatch_metric_alarm.primary_down.alarm_name
      ALARM_REGION   = var.region
      GLOBAL_CLUSTER = "${var.project}-global"
      TARGET_CLUSTER = data.aws_rds_cluster.standby.arn
    }
  }

  depends_on = [aws_cloudwatch_log_group.failover, aws_iam_role_policy.failover]
}

# Every minute (disabled when auto_failover = false)
resource "aws_cloudwatch_event_rule" "every_minute" {
  region              = var.dr_region
  name                = local.failover_name
  description         = "Check the main region and move the database if it is down"
  schedule_expression = "rate(1 minute)"
  state               = var.auto_failover ? "ENABLED" : "DISABLED"
}

resource "aws_cloudwatch_event_target" "failover" {
  region = var.dr_region
  rule   = aws_cloudwatch_event_rule.every_minute.name
  arn    = aws_lambda_function.failover.arn
}

resource "aws_lambda_permission" "events" {
  region        = var.dr_region
  statement_id  = "AllowEventBridge"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.failover.function_name
  principal     = "events.amazonaws.com"
  source_arn    = aws_cloudwatch_event_rule.every_minute.arn
}
