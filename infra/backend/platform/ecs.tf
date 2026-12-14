# ---------------------------------------------------------------------------
# ECS cluster: just a named group that services and tasks belong to. With
# Fargate there are no servers to manage: each task gets its own small VM
# that AWS runs for you, billed per second for the CPU and memory you ask for.
# ---------------------------------------------------------------------------

resource "aws_ecs_cluster" "main" {
  name = var.project

  # Container Insights = extra CloudWatch metrics per task. Useful, but it's
  # paid per metric, so it's off for a short run.
  setting {
    name  = "containerInsights"
    value = "disabled"
  }
}

# FARGATE = normal price. FARGATE_SPOT = ~70% cheaper, but AWS may stop a task
# with 2 minutes' notice when it needs the capacity back (ECS then starts a
# replacement). Services choose in step 4; regular FARGATE is the default.
resource "aws_ecs_cluster_capacity_providers" "main" {
  cluster_name       = aws_ecs_cluster.main.name
  capacity_providers = ["FARGATE", "FARGATE_SPOT"]

  default_capacity_provider_strategy {
    capacity_provider = "FARGATE"
    weight            = 1
  }
}

# ---------------------------------------------------------------------------
# Service discovery (Cloud Map): private DNS names for service-to-service calls.
#
# order-service needs to call product-service. Tasks get new IPs every time
# they restart, so instead of IPs it uses a name:
#   http://product-service.ecommerce.local:8083/api/products
# Each ECS service (step 4) registers its tasks' IPs under its name here.
# These names only work inside the VPC.
# ---------------------------------------------------------------------------

resource "aws_service_discovery_private_dns_namespace" "main" {
  name        = "${var.project}.local"
  description = "Private DNS names for backend services"
  vpc         = data.aws_vpc.backend.id
}
