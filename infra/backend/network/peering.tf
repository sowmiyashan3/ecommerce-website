# Standby region only: peering to the main VPC so Ohio pods can reach the
# database writer in Virginia (and the other way round after a failover)

data "aws_vpc" "primary" {
  count  = local.is_primary ? 0 : 1
  region = var.primary_region
  tags   = { Name = "${var.project}-backend-vpc" }
}

# Main region's app and data route tables
data "aws_route_tables" "primary" {
  count  = local.is_primary ? 0 : 1
  region = var.primary_region
  vpc_id = data.aws_vpc.primary[0].id

  filter {
    name   = "tag:Name"
    values = ["${var.project}-backend-app*", "${var.project}-backend-data"]
  }
}

resource "aws_vpc_peering_connection" "primary" {
  count       = local.is_primary ? 0 : 1
  vpc_id      = aws_vpc.main.id
  peer_vpc_id = data.aws_vpc.primary[0].id
  peer_region = var.primary_region

  tags = { Name = "${var.project}-backend-peering" }
}

# Accept it on the main region's side
resource "aws_vpc_peering_connection_accepter" "primary" {
  count                     = local.is_primary ? 0 : 1
  region                    = var.primary_region
  vpc_peering_connection_id = aws_vpc_peering_connection.primary[0].id
  auto_accept               = true

  tags = { Name = "${var.project}-backend-peering" }
}

# Here: app and data subnets -> main VPC
resource "aws_route" "to_primary" {
  for_each = local.is_primary ? {} : merge(
    { for i, rt in aws_route_table.app : "app-${i}" => rt.id },
    { data = aws_route_table.data.id },
  )

  route_table_id            = each.value
  destination_cidr_block    = data.aws_vpc.primary[0].cidr_block
  vpc_peering_connection_id = aws_vpc_peering_connection_accepter.primary[0].id
}

# Main region: app and data subnets -> this VPC
resource "aws_route" "from_primary" {
  for_each = local.is_primary ? toset([]) : toset(data.aws_route_tables.primary[0].ids)

  region                    = var.primary_region
  route_table_id            = each.value
  destination_cidr_block    = aws_vpc.main.cidr_block
  vpc_peering_connection_id = aws_vpc_peering_connection_accepter.primary[0].id
}
