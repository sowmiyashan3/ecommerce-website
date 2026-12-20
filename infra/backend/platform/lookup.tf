# Find the earlier layers by name/tag (no state files or pasted ids).

data "aws_caller_identity" "current" {}

data "aws_vpc" "backend" {
  tags = { Name = "${var.project}-backend-vpc" }
}

# The load balancer goes in the two PUBLIC subnets.
data "aws_subnets" "public" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "public" }
}

# Database login (data layer)
data "aws_secretsmanager_secret" "db" {
  name = "${var.project}/db-credentials"
}
