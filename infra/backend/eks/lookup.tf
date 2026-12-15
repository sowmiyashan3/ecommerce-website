# Earlier layers, found by name or tag.

data "aws_caller_identity" "current" {}

data "aws_vpc" "backend" {
  tags = { Name = "${var.project}-backend-vpc" }
}

data "aws_subnets" "app" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "app" }
}

data "aws_security_group" "alb" {
  name   = "${var.project}-alb"
  vpc_id = data.aws_vpc.backend.id
}
