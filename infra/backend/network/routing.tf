# ---------------------------------------------------------------------------
# Route tables are each subnet's signposts. The ONLY difference between a
# public, a private and an isolated subnet is what its 0.0.0.0/0 route says:
#   public -> internet gateway   (two-way internet)
#   app    -> NAT gateway        (outbound only)
#   data   -> (no such route)    (no internet)
# ---------------------------------------------------------------------------

# --- public ---------------------------------------------------------------

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }

  tags = { Name = "${var.project}-backend-public" }
}

resource "aws_route_table_association" "public" {
  count          = 2
  subnet_id      = aws_subnet.public[count.index].id
  route_table_id = aws_route_table.public.id
}

# --- NAT gateways ---------------------------------------------------------
# A NAT gateway sits in a PUBLIC subnet with a fixed public IP (Elastic IP).
# Private tasks send their outbound traffic to it; it forwards it to the
# internet and passes the replies back. Nothing can start a connection inward.
#
# We run ONE, in AZ a (nat_gateway_per_az = false). Both AZs' private subnets
# send their traffic to it. If AZ a went down, AZ b's tasks would lose outbound
# internet; production setups avoid that with one NAT per AZ (set it to true).
#
# Cost: about $0.045/hour (~$1.08/day), plus $0.045 per GB through it.
# This is the most expensive part of this step, and it runs even when idle.

locals {
  nat_count = var.nat_gateway_per_az ? 2 : 1
}

resource "aws_eip" "nat" {
  count  = local.nat_count
  domain = "vpc"
  tags   = { Name = "${var.project}-backend-nat-${local.az_letters[count.index]}" }
}

resource "aws_nat_gateway" "main" {
  count         = local.nat_count
  allocation_id = aws_eip.nat[count.index].id
  subnet_id     = aws_subnet.public[count.index].id

  tags = { Name = "${var.project}-backend-nat-${local.az_letters[count.index]}" }

  # The NAT needs the internet gateway to be attached first.
  depends_on = [aws_internet_gateway.main]
}

# --- app (private) --------------------------------------------------------
# One table shared by both AZs' app subnets: internet traffic -> the NAT.
# (With one NAT per AZ you'd need one table per AZ, each pointing at its
# own NAT. That's why nat_gateway_per_az = true creates two.)

resource "aws_route_table" "app" {
  count  = local.nat_count
  vpc_id = aws_vpc.main.id

  route {
    cidr_block     = "0.0.0.0/0"
    nat_gateway_id = aws_nat_gateway.main[count.index].id
  }

  tags = { Name = var.nat_gateway_per_az ? "${var.project}-backend-app-${local.az_letters[count.index]}" : "${var.project}-backend-app" }
}

resource "aws_route_table_association" "app" {
  count          = 2
  subnet_id      = aws_subnet.app[count.index].id
  route_table_id = aws_route_table.app[var.nat_gateway_per_az ? count.index : 0].id
}

# --- data (isolated) ------------------------------------------------------
# Only the built-in "local" route (anything inside 10.1.0.0/16). No way out.

resource "aws_route_table" "data" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-backend-data" }
}

resource "aws_route_table_association" "data" {
  count          = 2
  subnet_id      = aws_subnet.data[count.index].id
  route_table_id = aws_route_table.data.id
}
