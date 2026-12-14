# ---------------------------------------------------------------------------
# Find the network from step 1 by its tags. No ids copied by hand, and this
# layer doesn't need to read the network layer's state file.
# ---------------------------------------------------------------------------

data "aws_vpc" "backend" {
  tags = { Name = "${var.project}-backend-vpc" }
}

# The two isolated subnets: where the database lives.
data "aws_subnets" "data" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "data" }
}

# The two private app subnets: where ECS tasks and Lambdas will run.
# We need their address ranges for the database firewall rule.
data "aws_subnets" "app" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "app" }
}

data "aws_subnet" "app" {
  for_each = toset(data.aws_subnets.app.ids)
  id       = each.value
}

locals {
  app_cidrs = sort([for s in data.aws_subnet.app : s.cidr_block])
}
