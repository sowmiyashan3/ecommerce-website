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

# The payment Lambda still wears this security group.
data "aws_security_group" "tasks" {
  name   = "${var.project}-ecs-tasks"
  vpc_id = data.aws_vpc.backend.id
}

data "aws_secretsmanager_secret" "jwt" {
  name = "${var.project}/jwt-secret"
}

data "aws_secretsmanager_secret" "internal_api_key" {
  name = "${var.project}/internal-api-key"
}

# Image tag the deploy workflow saved in SSM
data "aws_ssm_parameter" "image_tag" {
  name = "/${var.project}/backend/image-tag"
}

# The EKS cluster (eks layer)
data "aws_eks_cluster" "main" {
  name = var.project
}

# Secret values, handed to the pods as a Kubernetes Secret (kubernetes.tf).
data "aws_secretsmanager_secret_version" "jwt" {
  secret_id = data.aws_secretsmanager_secret.jwt.id
}

data "aws_secretsmanager_secret_version" "internal_api_key" {
  secret_id = data.aws_secretsmanager_secret.internal_api_key.id
}

data "aws_secretsmanager_secret_version" "db" {
  secret_id = data.aws_db_instance.mysql.master_user_secret[0].secret_arn
}
