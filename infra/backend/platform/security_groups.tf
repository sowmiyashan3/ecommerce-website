# ---------------------------------------------------------------------------
# Two firewalls, chained together:
#
#   CloudFront ──80──▶ [alb] ──8081-8087──▶ [ecs-tasks] ──3306──▶ [mysql, step 2]
#                                           ▲      │
#                                           └──────┘ service-to-service calls
#
# Rules point at OTHER SECURITY GROUPS, not IP addresses: "allow traffic from
# anything wearing the alb badge". Tasks change IP constantly; badges don't.
# ---------------------------------------------------------------------------

resource "aws_security_group" "alb" {
  name        = "${var.project}-alb"
  description = "Public load balancer"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-alb" }
}

# Only CloudFront may reach the load balancer (step 7). AWS keeps a list of
# CloudFront's addresses (a "managed prefix list") up to date for us.
# Set alb_open_to_internet = true to test the ALB directly again.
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

# Outbound: anywhere. Covers MySQL (the database's own firewall decides),
# NAT to the internet (ECR, Secrets Manager, Bedrock, SES), and other tasks.
resource "aws_vpc_security_group_egress_rule" "tasks_all" {
  security_group_id = aws_security_group.tasks.id
  description       = "All outbound"
  ip_protocol       = "-1"
  cidr_ipv4         = "0.0.0.0/0"
}
