# Find the earlier layers by name/tag (no state files or pasted ids).

data "aws_caller_identity" "current" {}

data "aws_vpc" "backend" {
  tags = { Name = "${var.project}-backend-vpc" }
}

# The load balancer goes in the two PUBLIC subnets.
data "aws_subnets" "public" {
  filter {
    name   = "vpc-id"
    values = [data.aws_vpc.backend.id]
  }
  tags = { Tier = "public" }
}

# DB password secret from step 2
data "aws_db_instance" "mysql" {
  db_instance_identifier = "${var.project}-mysql"
}
