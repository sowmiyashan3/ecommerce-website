# Backend VPC with public, app and data subnets in 2 AZs

# First two AZs in the region
data "aws_availability_zones" "available" {
  state = "available"

  filter {
    name   = "opt-in-status"
    values = ["opt-in-not-required"]
  }
}

locals {
  is_primary = var.region == var.primary_region
  vpc_cidr   = local.is_primary ? var.vpc_cidr : var.dr_vpc_cidr

  azs = slice(data.aws_availability_zones.available.names, 0, 2)

  # cidrsubnet(10.1.0.0/16, 8, N) = 10.1.N.0/24 (256 addresses each).
  public_cidrs = [for i in range(2) : cidrsubnet(local.vpc_cidr, 8, i)]      # 10.1.0.0, 10.1.1.0
  app_cidrs    = [for i in range(2) : cidrsubnet(local.vpc_cidr, 8, 10 + i)] # 10.1.10.0, 10.1.11.0
  data_cidrs   = [for i in range(2) : cidrsubnet(local.vpc_cidr, 8, 20 + i)] # 10.1.20.0, 10.1.21.0

  # Short AZ letter for names: "us-east-1a" -> "a".
  az_letters = [for az in local.azs : substr(az, -1, 1)]
}

resource "aws_vpc" "main" {
  cidr_block           = local.vpc_cidr
  enable_dns_support   = true
  enable_dns_hostnames = true # needed for RDS and Cloud Map names

  tags = { Name = "${var.project}-backend-vpc" }
}

# Remove all rules from the default security group
resource "aws_default_security_group" "default" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-backend-default-unused" }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-backend-igw" }
}
