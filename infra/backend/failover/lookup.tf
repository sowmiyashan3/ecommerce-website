# Load balancers in both regions, the zone and the standby database

data "aws_route53_zone" "site" {
  name = var.domain_name
}

data "aws_lb" "primary" {
  name = "${var.project}-alb"
}

data "aws_lb" "standby" {
  region = var.dr_region
  name   = "${var.project}-alb"
}

data "aws_lb_target_group" "watched" {
  name = "${var.project}-${var.watched_service}"
}

# Where the writer moves to
data "aws_rds_cluster" "standby" {
  region             = var.dr_region
  cluster_identifier = "${var.project}-aurora"
}
