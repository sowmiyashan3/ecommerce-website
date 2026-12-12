# ---------------------------------------------------------------------------
# A security group is a firewall around the server.
# Inbound: only port 80 (HTTP) is open, so anyone can view the website.
# There is NO port 22 (SSH). When you need a shell on the server, use
# "Session Manager" in the AWS console instead (see server.tf): no open port,
# no key file to lose, and every session is logged.
# Outbound: the server may reach the internet (to install updates and nginx).
# ---------------------------------------------------------------------------

resource "aws_security_group" "web" {
  name        = "${var.project}-web"
  description = "Allow HTTP in, everything out"
  vpc_id      = aws_vpc.main.id
}

resource "aws_vpc_security_group_ingress_rule" "http" {
  security_group_id = aws_security_group.web.id
  description       = "HTTP from anywhere"
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "tcp"
  from_port         = 80
  to_port           = 80
}

resource "aws_vpc_security_group_egress_rule" "all" {
  security_group_id = aws_security_group.web.id
  description       = "All outbound traffic"
  cidr_ipv4         = "0.0.0.0/0"
  ip_protocol       = "-1" # -1 means every protocol and port
}
