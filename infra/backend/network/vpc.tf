# ---------------------------------------------------------------------------
# The backend network. Three layers ("tiers") of subnets, copied in 2 AZs:
#
#                         Internet
#                            │
#                    Internet Gateway
#                            │
#   ┌──────────── VPC 10.1.0.0/16 ─────────────────────────────────┐
#   │        AZ a                          AZ b                    │
#   │  public  10.1.0.0/24          public  10.1.1.0/24            │  ALB, NAT gateway
#   │     │ NAT (one, in AZ a, shared by both AZs)                   │
#   │  app     10.1.10.0/24         app     10.1.11.0/24           │  ECS tasks, Lambdas
#   │  data    10.1.20.0/24         data    10.1.21.0/24           │  RDS MySQL
#   └──────────────────────────────────────────────────────────────┘
#
# public : has a route to the internet gateway. Only the load balancer and the
#          NAT gateway live here. Nothing of ours gets a public IP.
# app    : private. Can call OUT to the internet through NAT (pull images,
#          call Bedrock, send email), but nobody can call IN.
# data   : private and isolated. No route to the internet at all, in or out.
#          The database only ever talks to the app subnets.
# ---------------------------------------------------------------------------

# The first two AZs in the region that need no opt-in (e.g. us-east-1a, 1b).
data "aws_availability_zones" "available" {
  state = "available"

  filter {
    name   = "opt-in-status"
    values = ["opt-in-not-required"]
  }
}

locals {
  azs = slice(data.aws_availability_zones.available.names, 0, 2)

  # cidrsubnet(10.1.0.0/16, 8, N) = 10.1.N.0/24 (256 addresses each).
  public_cidrs = [for i in range(2) : cidrsubnet(var.vpc_cidr, 8, i)]      # 10.1.0.0, 10.1.1.0
  app_cidrs    = [for i in range(2) : cidrsubnet(var.vpc_cidr, 8, 10 + i)] # 10.1.10.0, 10.1.11.0
  data_cidrs   = [for i in range(2) : cidrsubnet(var.vpc_cidr, 8, 20 + i)] # 10.1.20.0, 10.1.21.0

  # Short AZ letter for names: "us-east-1a" -> "a".
  az_letters = [for az in local.azs : substr(az, -1, 1)]
}

resource "aws_vpc" "main" {
  cidr_block           = var.vpc_cidr
  enable_dns_support   = true
  enable_dns_hostnames = true # needed for RDS endpoints, VPC endpoints and Cloud Map names

  tags = { Name = "${var.project}-backend-vpc" }
}

# A new VPC comes with a "default" security group that lets everything in it
# talk to everything else. Companies empty it, so any resource someone creates
# without choosing a group gets no access at all. Terraform takes it over here
# and removes all its rules.
resource "aws_default_security_group" "default" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-backend-default-unused" }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-backend-igw" }
}
