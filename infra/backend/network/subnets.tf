# Later layers find subnets by the Tier tag

resource "aws_subnet" "public" {
  count             = 2
  vpc_id            = aws_vpc.main.id
  cidr_block        = local.public_cidrs[count.index]
  availability_zone = local.azs[count.index]

  # No automatic public IPs
  map_public_ip_on_launch = false

  tags = {
    Name = "${var.project}-backend-public-${local.az_letters[count.index]}"
    Tier = "public"
  }
}

resource "aws_subnet" "app" {
  count             = 2
  vpc_id            = aws_vpc.main.id
  cidr_block        = local.app_cidrs[count.index]
  availability_zone = local.azs[count.index]

  tags = {
    Name = "${var.project}-backend-app-${local.az_letters[count.index]}"
    Tier = "app"
  }
}

resource "aws_subnet" "data" {
  count             = 2
  vpc_id            = aws_vpc.main.id
  cidr_block        = local.data_cidrs[count.index]
  availability_zone = local.azs[count.index]

  tags = {
    Name = "${var.project}-backend-data-${local.az_letters[count.index]}"
    Tier = "data"
  }
}
