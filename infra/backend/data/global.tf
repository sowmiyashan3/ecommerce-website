# Aurora Global Database: the main cluster copied to the standby region
# (storage-level copy, usually under 1 second behind)

# Main region: turn the existing cluster into a global database
resource "aws_rds_global_cluster" "main" {
  count                        = local.is_primary && local.global_on ? 1 : 0
  global_cluster_identifier    = "${var.project}-global"
  source_db_cluster_identifier = aws_rds_cluster.aurora.arn
  force_destroy                = true # destroy takes the cluster out first
}

# Standby region: what to join
data "aws_rds_global_cluster" "main" {
  count      = local.is_primary ? 0 : 1
  region     = var.primary_region
  identifier = "${var.project}-global"
}

# The copy is encrypted with this region's RDS key
data "aws_kms_alias" "rds" {
  count = local.is_primary ? 0 : 1
  name  = "alias/aws/rds"
}

# Pods in each region may reach the database in the other one (over the peering)

data "aws_vpc" "primary" {
  count  = local.is_primary ? 0 : 1
  region = var.primary_region
  tags   = { Name = "${var.project}-backend-vpc" }
}

data "aws_subnets" "primary_app" {
  count  = local.is_primary ? 0 : 1
  region = var.primary_region
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.primary[0].id]
  }
  tags = { Tier = "app" }
}

data "aws_subnet" "primary_app" {
  for_each = local.is_primary ? toset([]) : toset(data.aws_subnets.primary_app[0].ids)
  region   = var.primary_region
  id       = each.value
}

data "aws_security_group" "primary_aurora" {
  count  = local.is_primary ? 0 : 1
  region = var.primary_region
  name   = "${var.project}-aurora"
  vpc_id = data.aws_vpc.primary[0].id
}

# Standby database: MySQL from the main region's pods
resource "aws_vpc_security_group_ingress_rule" "aurora_from_primary" {
  for_each = toset([for s in data.aws_subnet.primary_app : s.cidr_block])

  security_group_id = aws_security_group.aurora.id
  description       = "MySQL from main region app subnet ${each.value}"
  ip_protocol       = "tcp"
  from_port         = 3306
  to_port           = 3306
  cidr_ipv4         = each.value
}

# Main database: MySQL from this region's pods
resource "aws_vpc_security_group_ingress_rule" "primary_from_here" {
  for_each = local.is_primary ? toset([]) : toset(local.app_cidrs)

  region            = var.primary_region
  security_group_id = data.aws_security_group.primary_aurora[0].id
  description       = "MySQL from ${var.region} app subnet ${each.value}"
  ip_protocol       = "tcp"
  from_port         = 3306
  to_port           = 3306
  cidr_ipv4         = each.value
}
