# OLD single MySQL server, replaced by Aurora (aurora.tf). Delete this file to remove it.
# Main region only.

# RDS needs subnets in two AZs
resource "aws_db_subnet_group" "main" {
  count      = local.is_primary ? 1 : 0
  name       = "${var.project}-mysql"
  subnet_ids = data.aws_subnets.data.ids
  tags       = { Name = "${var.project}-mysql" }
}

# Only allow MySQL from the app subnets
resource "aws_security_group" "mysql" {
  count       = local.is_primary ? 1 : 0
  name        = "${var.project}-mysql"
  description = "MySQL from the backend app subnets only"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-mysql" }
}

resource "aws_vpc_security_group_ingress_rule" "mysql_from_app" {
  for_each = local.is_primary ? toset(local.app_cidrs) : toset([])

  security_group_id = aws_security_group.mysql[0].id
  description       = "MySQL from app subnet ${each.value}"
  ip_protocol       = "tcp"
  from_port         = 3306
  to_port           = 3306
  cidr_ipv4         = each.value
}
# No egress rule: the database never needs to start a connection itself.

# Raise max connections (default was too low)
resource "aws_db_parameter_group" "mysql" {
  count  = local.is_primary ? 1 : 0
  name   = "${var.project}-mysql84"
  family = "mysql8.4"

  parameter {
    name  = "max_connections"
    value = "150"
  }
}

resource "aws_db_instance" "mysql" {
  count          = local.is_primary ? 1 : 0
  identifier     = "${var.project}-mysql"
  engine         = "mysql"
  engine_version = "8.4" # same major version as docker-compose
  instance_class = var.db_instance_class

  allocated_storage = 20 # GB, the minimum
  storage_type      = "gp3"
  storage_encrypted = true # encrypted, free

  # AWS creates the password and keeps it in Secrets Manager
  username                    = var.db_username
  manage_master_user_password = true

  parameter_group_name   = aws_db_parameter_group.mysql[0].name
  db_subnet_group_name   = aws_db_subnet_group.main[0].name
  vpc_security_group_ids = [aws_security_group.mysql[0].id]
  publicly_accessible    = false # no public IP
  multi_az               = false # true would add a standby copy (double cost)

  backup_retention_period    = 1 # 1 day of backups
  auto_minor_version_upgrade = true

  # Built for a 2-3 day run that ends with `terraform destroy`:
  deletion_protection      = false # set true in production
  skip_final_snapshot      = true  # no snapshot left after destroy
  delete_automated_backups = true
  apply_immediately        = true # apply changes right away

  tags = { Name = "${var.project}-mysql" }
}

output "mysql_endpoint" {
  description = "Old MySQL server (goes away with this file)."
  value       = one(aws_db_instance.mysql[*].address)
}

moved {
  from = aws_db_subnet_group.main
  to   = aws_db_subnet_group.main[0]
}

moved {
  from = aws_security_group.mysql
  to   = aws_security_group.mysql[0]
}

moved {
  from = aws_db_parameter_group.mysql
  to   = aws_db_parameter_group.mysql[0]
}

moved {
  from = aws_db_instance.mysql
  to   = aws_db_instance.mysql[0]
}
