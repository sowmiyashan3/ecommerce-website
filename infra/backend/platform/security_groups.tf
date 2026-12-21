# Security groups for the ALB and the ECS tasks

resource "aws_security_group" "alb" {
  name        = "${var.project}-alb"
  description = "Public load balancer"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-alb" }
}

# Only CloudFront can reach the ALB
data "aws_ec2_managed_prefix_list" "cloudfront" {
  name = "com.amazonaws.global.cloudfront.origin-facing"
}

resource "aws_vpc_security_group_ingress_rule" "alb_http" {
  security_group_id = aws_security_group.alb.id
  description       = var.alb_open_to_internet ? "HTTP from the internet" : "HTTP from CloudFront only"
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
  cidr_ipv4         = var.alb_open_to_internet ? "0.0.0.0/0" : null
  prefix_list_id    = var.alb_open_to_internet ? null : data.aws_ec2_managed_prefix_list.cloudfront.id
}

# The ALB may only talk to the service ports of the tasks.
resource "aws_vpc_security_group_egress_rule" "alb_to_tasks" {
  security_group_id            = aws_security_group.alb.id
  description                  = "To ECS tasks"
  ip_protocol                  = "tcp"
  from_port                    = local.port_from
  to_port                      = local.port_to
  referenced_security_group_id = aws_security_group.tasks.id
}

resource "aws_security_group" "tasks" {
  name        = "${var.project}-ecs-tasks"
  description = "Backend ECS tasks"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-ecs-tasks" }
}

resource "aws_vpc_security_group_ingress_rule" "tasks_from_alb" {
  security_group_id            = aws_security_group.tasks.id
  description                  = "From the load balancer"
  ip_protocol                  = "tcp"
  from_port                    = local.port_from
  to_port                      = local.port_to
  referenced_security_group_id = aws_security_group.alb.id
}

resource "aws_vpc_security_group_ingress_rule" "tasks_from_tasks" {
  security_group_id            = aws_security_group.tasks.id
  description                  = "Service-to-service calls"
  ip_protocol                  = "tcp"
  from_port                    = local.port_from
  to_port                      = local.port_to
  referenced_security_group_id = aws_security_group.tasks.id
}

# Allow all outbound
resource "aws_vpc_security_group_egress_rule" "tasks_all" {
  security_group_id = aws_security_group.tasks.id
  description       = "All outbound"
  ip_protocol       = "-1"
  cidr_ipv4         = "0.0.0.0/0"
}

# Main region with a standby: Route 53 health checkers may call the load balancer
# (own group, the prefix list is big)
data "aws_ec2_managed_prefix_list" "route53_health" {
  count = local.is_primary && local.global_on ? 1 : 0
  name  = "com.amazonaws.${var.region}.route53-healthchecks"
}

resource "aws_security_group" "alb_health" {
  count       = local.is_primary && local.global_on ? 1 : 0
  name        = "${var.project}-alb-health"
  description = "Route 53 health checks to the load balancer"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-alb-health" }
}

resource "aws_vpc_security_group_ingress_rule" "alb_health" {
  count             = local.is_primary && local.global_on ? 1 : 0
  security_group_id = aws_security_group.alb_health[0].id
  description       = "HTTP from Route 53 health checkers"
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
  prefix_list_id    = data.aws_ec2_managed_prefix_list.route53_health[0].id
}
