# Logs, role, task definition, target group and ECS service for each service

# Logs (kept 3 days)
resource "aws_cloudwatch_log_group" "service" {
  for_each          = local.services
  name              = "/ecs/${var.project}/${each.key}"
  retention_in_days = 3
}

# Task role
data "aws_iam_policy_document" "ecs_tasks_assume" {
  statement {
    actions = ["sts:AssumeRole"]
    principals {
      type        = "Service"
      identifiers = ["ecs-tasks.amazonaws.com"]
    }
  }
}

resource "aws_iam_role" "task" {
  for_each           = local.services
  name               = "${var.project}-${each.key}-task"
  assume_role_policy = data.aws_iam_policy_document.ecs_tasks_assume.json
}

# ECS Exec for debugging
data "aws_iam_policy_document" "ecs_exec" {
  statement {
    actions = [
      "ssmmessages:CreateControlChannel", "ssmmessages:CreateDataChannel",
      "ssmmessages:OpenControlChannel", "ssmmessages:OpenDataChannel",
    ]
    resources = ["*"]
  }
}

resource "aws_iam_role_policy" "ecs_exec" {
  for_each = local.services
  name     = "ecs-exec"
  role     = aws_iam_role.task[each.key].id
  policy   = data.aws_iam_policy_document.ecs_exec.json
}

# Task definition
resource "aws_ecs_task_definition" "service" {
  for_each = local.services

  family                   = "${var.project}-${each.key}"
  requires_compatibilities = ["FARGATE"]
  network_mode             = "awsvpc" # each task gets its own private IP in the VPC
  cpu                      = each.value.cpu
  memory                   = each.value.memory
  execution_role_arn       = data.aws_iam_role.ecs_execution.arn # ECS: pull image, read secrets
  task_role_arn            = aws_iam_role.task[each.key].arn     # the app's own permissions

  runtime_platform {
    operating_system_family = "LINUX"
    cpu_architecture        = "X86_64" # GitHub's runners build x86 images
  }

  container_definitions = jsonencode([{
    name      = each.key
    image     = "${data.aws_ecr_repository.backend.repository_url}:${each.key}-${local.image_tag}"
    essential = true

    portMappings = [{ containerPort = each.value.port, protocol = "tcp" }]

    # Plain settings (visible in the console).
    environment = [for k, v in merge(local.service_urls, {
      SERVER_PORT          = tostring(each.value.port)
      DB_URL               = "jdbc:mysql://${data.aws_db_instance.mysql.address}:${data.aws_db_instance.mysql.port}/${each.value.database}?createDatabaseIfNotExist=true"
      CORS_ALLOWED_ORIGINS = local.cors_allowed_origins
      COOKIE_SECURE        = tostring(local.cookie_secure)
      ADMIN_EMAILS         = var.admin_emails
      AWS_ENABLED          = "false" # turned on in aws_access.tf
      AWS_REGION           = var.region
      # Small DB pools so we don't hit the connection limit
      SPRING_DATASOURCE_HIKARI_MAXIMUMPOOLSIZE = "4"
      SPRING_DATASOURCE_HIKARI_MINIMUMIDLE     = "1"
      }, lookup(local.aws_env, each.key, {})) : { name = k, value = v }
    ]

    # Secrets from Secrets Manager
    secrets = [
      { name = "JWT_SECRET", valueFrom = data.aws_secretsmanager_secret.jwt.arn },
      { name = "INTERNAL_API_KEY", valueFrom = data.aws_secretsmanager_secret.internal_api_key.arn },
      { name = "DB_USERNAME", valueFrom = "${data.aws_db_instance.mysql.master_user_secret[0].secret_arn}:username::" },
      { name = "DB_PASSWORD", valueFrom = "${data.aws_db_instance.mysql.master_user_secret[0].secret_arn}:password::" },
    ]

    logConfiguration = {
      logDriver = "awslogs"
      options = {
        awslogs-group         = aws_cloudwatch_log_group.service[each.key].name
        awslogs-region        = var.region
        awslogs-stream-prefix = "app"
      }
    }
  }])
}

# Target group and path rule
resource "aws_lb_target_group" "service" {
  for_each = local.services

  name        = substr("${var.project}-${trimsuffix(each.key, "-service")}", 0, 32)
  port        = each.value.port
  protocol    = "HTTP"
  vpc_id      = data.aws_vpc.backend.id
  target_type = "ip" # Fargate tasks are registered by their private IP

  # Health check every 15s
  health_check {
    path                = "${each.value.path}/health"
    matcher             = "200"
    interval            = 15
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }

  deregistration_delay = 30 # seconds to finish open requests before a task is removed
}

resource "aws_lb_listener_rule" "service" {
  for_each = local.services

  listener_arn = data.aws_lb_listener.http.arn
  priority     = each.value.priority

  condition {
    path_pattern {
      values = [each.value.path, "${each.value.path}/*"]
    }
  }

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.service[each.key].arn
  }
}

# Cloud Map name
resource "aws_service_discovery_service" "service" {
  for_each = local.services
  name     = each.key

  dns_config {
    namespace_id   = data.aws_service_discovery_dns_namespace.main.id
    routing_policy = "MULTIVALUE"
    dns_records {
      type = "A"
      ttl  = 10
    }
  }

  force_destroy = true # remove leftover instances on destroy
}

# ECS service
resource "aws_ecs_service" "service" {
  for_each = local.services

  name                   = each.key
  cluster                = data.aws_ecs_cluster.main.arn
  task_definition        = aws_ecs_task_definition.service[each.key].arn
  desired_count          = var.desired_count
  enable_execute_command = true

  capacity_provider_strategy {
    capacity_provider = var.use_fargate_spot ? "FARGATE_SPOT" : "FARGATE"
    weight            = 1
  }

  # Private subnets, no public IP: reachable only through the load balancer.
  network_configuration {
    subnets          = data.aws_subnets.app.ids
    security_groups  = [data.aws_security_group.tasks.id]
    assign_public_ip = false
  }

  load_balancer {
    target_group_arn = aws_lb_target_group.service[each.key].arn
    container_name   = each.key
    container_port   = each.value.port
  }

  service_registries {
    registry_arn = aws_service_discovery_service.service[each.key].arn
  }

  # Give Spring time to start
  health_check_grace_period_seconds = 180

  # Rolling deploy
  deployment_minimum_healthy_percent = 100
  deployment_maximum_percent         = 200

  # Roll back if the new version never gets healthy
  deployment_circuit_breaker {
    enable   = true
    rollback = true
  }

  # Wait until the new tasks are healthy
  wait_for_steady_state = true

  depends_on = [aws_lb_listener_rule.service]
}
