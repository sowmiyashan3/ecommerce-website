# Find the network from step 1 by its tags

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

# App subnets, needed for the DB firewall rule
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
