# ECS cluster (Fargate, no servers to manage)

resource "aws_ecs_cluster" "main" {
  name = var.project

  # Off to save money
  setting {
    name  = "containerInsights"
    value = "disabled"
  }
}

# Fargate or Fargate Spot (cheaper but can be stopped)
resource "aws_ecs_cluster_capacity_providers" "main" {
  cluster_name       = aws_ecs_cluster.main.name
  capacity_providers = ["FARGATE", "FARGATE_SPOT"]

  default_capacity_provider_strategy {
    capacity_provider = "FARGATE"
    weight            = 1
  }
}

# Private DNS names so services can call each other

resource "aws_service_discovery_private_dns_namespace" "main" {
  name        = "${var.project}.local"
  description = "Private DNS names for backend services"
  vpc         = data.aws_vpc.backend.id
}
