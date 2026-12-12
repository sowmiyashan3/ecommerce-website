# ---------------------------------------------------------------------------
# The network: your own private piece of AWS, and a door to the internet.
#
#   Internet
#      │
#   Internet Gateway  (the door)
#      │
#   VPC 10.0.0.0/16   (your private network, 65,536 addresses)
#      └─ Public subnet 10.0.1.0/24  (one "room" in one data centre)
#            └─ EC2 server
# ---------------------------------------------------------------------------

# Lists the data centres ("availability zones") in the region, e.g. us-east-1a.
data "aws_availability_zones" "available" {
  state = "available"
}

resource "aws_vpc" "main" {
  cidr_block           = "10.0.0.0/16"
  enable_dns_support   = true
  enable_dns_hostnames = true # gives the server a public DNS name too

  tags = { Name = "${var.project}-vpc" }
}

resource "aws_internet_gateway" "main" {
  vpc_id = aws_vpc.main.id
  tags   = { Name = "${var.project}-igw" }
}

resource "aws_subnet" "public" {
  vpc_id                  = aws_vpc.main.id
  cidr_block              = "10.0.1.0/24"
  availability_zone       = data.aws_availability_zones.available.names[0]
  map_public_ip_on_launch = true

  tags = { Name = "${var.project}-public-a" }
}

# A route table is the subnet's "signpost": traffic for anywhere that isn't
# inside the VPC (0.0.0.0/0) goes out through the internet gateway.
# That route is exactly what makes a subnet "public".
resource "aws_route_table" "public" {
  vpc_id = aws_vpc.main.id

  route {
    cidr_block = "0.0.0.0/0"
    gateway_id = aws_internet_gateway.main.id
  }

  tags = { Name = "${var.project}-public" }
}

resource "aws_route_table_association" "public" {
  subnet_id      = aws_subnet.public.id
  route_table_id = aws_route_table.public.id
}
