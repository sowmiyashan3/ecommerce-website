# ---------------------------------------------------------------------------
# payment-service as an AWS Lambda (step 5b), not an ECS service.
#
#   ALB /api/payments/*  ──▶  target group (type lambda)  ──▶  alias "live"
#                                                               │
#                                                   version N (SnapStart snapshot)
#
# Why Lambda for payments: it's called rarely (once per order), so paying for a task
# that runs 24/7 makes little sense. Lambda costs nothing while idle.
#
# Why SnapStart: Spring Boot needs ~10 s to start, far too slow for a request that
# arrives on a "cold" Lambda. With SnapStart, Lambda starts Spring ONCE when a new
# version is published, snapshots the memory, and resumes from that snapshot in ~1 s.
# Snapshots belong to published versions, so the load balancer calls the alias
# "live", which always points at the newest version.
#
# It runs inside the VPC (app subnets, same security group as the ECS tasks) so it
# can reach MySQL and call order-service.ecommerce.local, like the other services.
# ---------------------------------------------------------------------------

data "aws_caller_identity" "current" {}

locals {
  payment_name     = "${var.project}-payment"
  artifacts_bucket = "${var.project}-lambda-artifacts-${data.aws_caller_identity.current.account_id}"
}

resource "aws_cloudwatch_log_group" "payment" {
  name              = "/aws/lambda/${local.payment_name}"
  retention_in_days = 3
}

# --- permissions --------------------------------------------------------------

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

# AWS's ready-made policy for a Lambda in a VPC: create its network interfaces
# in the subnets + write CloudWatch logs.
resource "aws_iam_role_policy_attachment" "payment_vpc" {
  role       = aws_iam_role.payment.name
  policy_arn = "arn:aws:iam::aws:policy/service-role/AWSLambdaVPCAccessExecutionRole"
}

# On ECS, ECS reads the secrets for the app. A Lambda reads them itself at start-up
# (AwsSecretsEnvironmentPostProcessor.java), so its own role needs the permission.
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

# IAM is "eventually consistent": a brand-new role's permissions take a few
# seconds to reach every AWS service. Lambda checks the role right away when it
# creates a function in a VPC, and fails with "InsufficientRolePermissions" if it
# looks too early. So wait 20 seconds after the permissions are attached.
resource "time_sleep" "payment_role" {
  create_duration = "20s"

  triggers = {
    vpc_policy     = aws_iam_role_policy_attachment.payment_vpc.id
    secrets_policy = aws_iam_role_policy.payment_secrets.id
  }
}

# --- the function ---------------------------------------------------------------

resource "aws_lambda_function" "payment" {
  function_name = local.payment_name
  role          = aws_iam_role.payment.arn
  runtime       = "java21"
  handler       = "com.mart_clone.payment_service.lambda.StreamLambdaHandler::handleRequest"
  architectures = ["x86_64"]

  # The zip the deploy workflow uploaded for this commit.
  s3_bucket = local.artifacts_bucket
  s3_key    = "payment-service/${local.image_tag}.zip"

  # Lambda gives CPU in proportion to memory: 2 GB = ~1.2 vCPU, so Spring starts
  # (and the snapshot is made) faster. You only pay while a request runs.
  memory_size = 2048
  timeout     = 30

  publish = true # every code change creates a new numbered version...
  snap_start {
    apply_on = "PublishedVersions" # ...and each version gets a SnapStart snapshot
  }

  vpc_config {
    subnet_ids         = data.aws_subnets.app.ids
    security_group_ids = [data.aws_security_group.tasks.id]
  }

  environment {
    variables = merge(local.service_urls, {
      DB_URL               = "jdbc:mysql://${data.aws_db_instance.mysql.address}:${data.aws_db_instance.mysql.port}/thangamart_payment?createDatabaseIfNotExist=true"
      CORS_ALLOWED_ORIGINS = local.cors_allowed_origins
      AWS_ENABLED          = "false" # nothing reads PaymentCompleted events yet; they're logged
      # Each Lambda instance handles one request at a time, so 2 connections is
      # enough, and many instances mustn't exhaust the small database.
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

# With SnapStart, a new version stays "Pending" for a few minutes while Lambda
# starts Spring and takes the snapshot. The load balancer refuses a target that
# isn't "Active" yet, so wait for it (uses the AWS CLI on the machine running
# Terraform: the GitHub runner, or your laptop).
resource "terraform_data" "payment_version_ready" {
  triggers_replace = [aws_lambda_function.payment.version]

  provisioner "local-exec" {
    command = "aws lambda wait published-version-active --region ${var.region} --function-name ${aws_lambda_function.payment.function_name} --qualifier ${aws_lambda_function.payment.version}"
  }
}

# --- load balancer: /api/payments/* -> the alias ---------------------------------

resource "aws_lb_target_group" "payment" {
  name        = "${var.project}-payment"
  target_type = "lambda"

  # Send headers as lists (and accept them back as lists), the format the
  # Java adapter reads and writes.
  lambda_multi_value_headers_enabled = true
}

# The load balancer may invoke the alias (and nothing else may, via this rule).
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
