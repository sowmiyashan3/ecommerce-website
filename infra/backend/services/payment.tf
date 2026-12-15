# payment-service runs as a Lambda with SnapStart

data "aws_caller_identity" "current" {}

locals {
  payment_name     = "${var.project}-payment"
  artifacts_bucket = "${var.project}-lambda-artifacts-${data.aws_caller_identity.current.account_id}"
}

resource "aws_cloudwatch_log_group" "payment" {
  name              = "/aws/lambda/${local.payment_name}"
  retention_in_days = 3
}

# Permissions

data "aws_iam_policy_document" "lambda_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["lambda.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "payment" {
  name               = "${var.project}-payment-lambda"
  assume_role_policy = data.aws_iam_policy_document.lambda_assume.json
}

# Lets the Lambda run in the VPC and write logs
resource "aws_iam_role_policy_attachment" "payment_vpc" {
  role       = aws_iam_role.payment.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaVPCAccessExecutionRole"
}

# Lambda reads its own secrets at startup
data "aws_iam_policy_document" "payment_secrets" {
  statement {
    actions = ["secretsmanager:GetSecretValue"]
    resources = [
      data.aws_secretsmanager_secret.jwt.arn,
      data.aws_secretsmanager_secret.internal_api_key.arn,
      data.aws_db_instance.mysql.master_user_secret[0].secret_arn,
    ]
  }
}

resource "aws_iam_role_policy" "payment_secrets" {
  name   = "read-secrets"
  role   = aws_iam_role.payment.id
  policy = data.aws_iam_policy_document.payment_secrets.json
}

# Wait for new IAM permissions to spread
resource "time_sleep" "payment_role" {
  create_duration = "20s"

  triggers = {
    vpc_policy     = aws_iam_role_policy_attachment.payment_vpc.id
    secrets_policy = aws_iam_role_policy.payment_secrets.id
  }
}

# The function

resource "aws_lambda_function" "payment" {
  function_name = local.payment_name
  role          = aws_iam_role.payment.arn
  runtime       = "java21"
  handler       = "com.mart_clone.payment_service.lambda.StreamLambdaHandler::handleRequest"
  architectures = ["x86_64"]

  # The zip the deploy workflow uploaded for this commit.
  s3_bucket = local.artifacts_bucket
  s3_key    = "payment-service/${local.image_tag}.zip"

  # More memory means more CPU and faster startup
  memory_size = 2048
  timeout     = 30

  publish = true # new version on every change
  snap_start {
    apply_on = "PublishedVersions" # snapshot for each version
  }

  vpc_config {
    subnet_ids         = data.aws_subnets.app.ids
    security_group_ids = [data.aws_security_group.tasks.id]
  }

  environment {
    variables = merge(local.lambda_service_urls, {
      DB_URL               = "jdbc:mysql://${data.aws_db_instance.mysql.address}:${data.aws_db_instance.mysql.port}/thangamart_payment?createDatabaseIfNotExist=true"
      CORS_ALLOWED_ORIGINS = local.cors_allowed_origins
      AWS_ENABLED          = "false" # payment events are just logged
      # One request at a time, so 2 connections is enough
      SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE = "2"
      SPRING_DATASOURCE_HIKARI_MINIMUMIDLE     = "0"
      # Not the secrets themselves, only where to find them (read at start-up).
      JWT_SECRET_ARN       = data.aws_secretsmanager_secret.jwt.arn
      INTERNAL_API_KEY_ARN = data.aws_secretsmanager_secret.internal_api_key.arn
      DB_SECRET_ARN        = data.aws_db_instance.mysql.master_user_secret[0].secret_arn
    })
  }

  depends_on = [
    aws_cloudwatch_log_group.payment,
    time_sleep.payment_role,
  ]
}

# "live" always points at the newest published version (and its snapshot).
resource "aws_lambda_alias" "payment_live" {
  name             = "live"
  function_name    = aws_lambda_function.payment.function_name
  function_version = aws_lambda_function.payment.version

  # Only switch traffic once the new version's snapshot is ready (see below).
  depends_on = [terraform_data.payment_version_ready]
}

# Wait for the new version to be Active
resource "terraform_data" "payment_version_ready" {
  triggers_replace = [aws_lambda_function.payment.version]

  provisioner "local-exec" {
    command = "aws lambda wait published-version-active --region ${var.region} --function-name ${aws_lambda_function.payment.function_name} --qualifier ${aws_lambda_function.payment.version}"
  }
}

# Load balancer rule for /api/payments

resource "aws_lb_target_group" "payment" {
  name        = "${var.project}-payment"
  target_type = "lambda"

  # Headers as lists for the Java adapter
  lambda_multi_value_headers_enabled = true
}

# Let the load balancer invoke the alias
resource "aws_lambda_permission" "payment_from_alb" {
  statement_id  = "AllowLoadBalancer"
  action        = "lambda:InvokeFunction"
  function_name = aws_lambda_function.payment.function_name
  qualifier     = aws_lambda_alias.payment_live.name
  principal     = "elasticloadbalancing.amazonaws.com"
  source_arn    = aws_lb_target_group.payment.arn
}

resource "aws_lb_target_group_attachment" "payment" {
  target_group_arn = aws_lb_target_group.payment.arn
  target_id        = aws_lambda_alias.payment_live.arn
  depends_on       = [aws_lambda_permission.payment_from_alb]
}

resource "aws_lb_listener_rule" "payment" {
  listener_arn = data.aws_lb_listener.http.arn
  priority     = 60

  condition {
    path_pattern {
      values = ["/api/payments", "/api/payments/*"]
    }
  }

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.payment.arn
  }
}
