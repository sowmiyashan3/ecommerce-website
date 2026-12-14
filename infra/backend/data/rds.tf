# ---------------------------------------------------------------------------
# RDS MySQL: one database SERVER, seven databases inside it.
#
# Each service already uses its own database (thangamart_auth,
# thangamart_product, ...) and creates it on first start
# (createDatabaseIfNotExist=true in its DB_URL). So we only make the server.
#
#   app subnets (ECS tasks) ──3306──▶ [ security group ] ──▶ RDS in data subnets
#
# Companies often give each service its own server. For a demo that's 7x the
# cost for no visible difference, so one server with separate databases is
# the usual middle ground.
# ---------------------------------------------------------------------------

# Which subnets RDS may use. Two AZs are required, even for a single instance.
resource "aws_db_subnet_group" "main" {
  name       = "${var.project}-mysql"
  subnet_ids = data.aws_subnets.data.ids
  tags       = { Name = "${var.project}-mysql" }
}

# The database's firewall: only MySQL (3306), only from the app subnets.
# Nothing else in the VPC, and nothing on the internet, can even try to log in.
resource "aws_security_group" "mysql" {
  name        = "${var.project}-mysql"
  description = "MySQL from the backend app subnets only"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-mysql" }
}

resource "aws_vpc_security_group_ingress_rule" "mysql_from_app" {
  for_each = toset(local.app_cidrs)

  security_group_id = aws_security_group.mysql.id
  description       = "MySQL from app subnet ${each.value}"
  ip_protocol       = "tcp"
  from_port         = 3306
  to_port           = 3306
  cidr_ipv4         = each.value
}
# No egress rule: the database never needs to start a connection itself.

# Database settings. The default for this size allows only ~60 connections,
# which 5 Spring services + Lambdas ran out of during deploys ("Too many
# connections"). 150 is safe for 1 GB of RAM with these small, mostly idle pools.
resource "aws_db_parameter_group" "mysql" {
  name   = "${var.project}-mysql84"
  family = "mysql8.4"

  parameter {
    name  = "max_connections"
    value = "150"
  }
}

resource "aws_db_instance" "mysql" {
  identifier     = "${var.project}-mysql"
  engine         = "mysql"
  engine_version = "8.4" # same major version as docker-compose; AWS picks the latest 8.4.x
  instance_class = var.db_instance_class

  allocated_storage = 20 # GB, the minimum
  storage_type      = "gp3"
  storage_encrypted = true # encrypted at rest with an AWS-managed key, free

  # The password: AWS generates it and stores it in Secrets Manager as
  # {"username": "...", "password": "..."}. Terraform never sees it, so it's
  # not in the state file, the plan output or GitHub logs. ECS will read it
  # straight from the secret when a task starts (step 4).
  username                    = var.db_username
  manage_master_user_password = true

  parameter_group_name   = aws_db_parameter_group.mysql.name
  db_subnet_group_name   = aws_db_subnet_group.main.name
  vpc_security_group_ids = [aws_security_group.mysql.id]
  publicly_accessible    = false # no public IP, and the data subnets have no internet route anyway
  multi_az               = false # true = a standby copy in the other AZ (doubles the cost)

  backup_retention_period    = 1 # keep 1 day of automatic backups
  auto_minor_version_upgrade = true

  # Built for a 2-3 day run that ends with `terraform destroy`:
  deletion_protection      = false # a company would set true in production
  skip_final_snapshot      = true  # no leftover snapshot to pay for after destroy
  delete_automated_backups = true
  apply_immediately        = true # apply changes now, not in the next maintenance window

  tags = { Name = "${var.project}-mysql" }
}
