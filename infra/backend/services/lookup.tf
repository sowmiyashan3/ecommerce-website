# Everything from the earlier layers, found by name or tag.

data "aws_vpc" "backend" {
  tags = { Name = "${var.project}-backend-vpc" }
}

data "aws_subnets" "app" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "app" }
}

data "aws_db_instance" "mysql" {
  db_instance_identifier = "${var.project}-mysql"
}

data "aws_ecs_cluster" "main" {
  cluster_name = var.project
}

data "aws_ecr_repository" "backend" {
  name = "${var.project}-backend"
}

data "aws_lb" "main" {
  name = "${var.project}-alb"
}

data "aws_lb_listener" "http" {
  load_balancer_arn = data.aws_lb.main.arn
  port              = 80
}

data "aws_security_group" "tasks" {
  name   = "${var.project}-ecs-tasks"
  vpc_id = data.aws_vpc.backend.id
}

data "aws_iam_role" "ecs_execution" {
  name = "${var.project}-ecs-execution"
}

data "aws_secretsmanager_secret" "jwt" {
  name = "${var.project}/jwt-secret"
}

data "aws_secretsmanager_secret" "internal_api_key" {
  name = "${var.project}/internal-api-key"
}

data "aws_service_discovery_dns_namespace" "main" {
  name = "${var.project}.local"
  type = "DNS_PRIVATE"
}

# Which build to run. The deploy workflow pushes images tagged
# <service>-<git sha> and then writes that sha here before running Terraform.
# Keeping it in AWS (not in a Terraform variable) means a plain
# `terraform plan` / `apply` always uses whatever is currently deployed.
data "aws_ssm_parameter" "image_tag" {
  name = "/${var.project}/backend/image-tag"
}
