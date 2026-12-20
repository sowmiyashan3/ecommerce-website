# Aurora MySQL Serverless v2: one cluster, each service makes its own database in it.
# Ready to become an Aurora Global Database later (second region).

# Newest Aurora MySQL 8.4 release in this region
data "aws_rds_engine_version" "aurora" {
  engine  = "aurora-mysql"
  version = var.aurora_mysql_version
  latest  = true
}

resource "aws_db_subnet_group" "aurora" {
  name       = "${var.project}-aurora"
  subnet_ids = data.aws_subnets.data.ids
  tags       = { Name = "${var.project}-aurora" }
}

# Only allow MySQL from the app subnets (pods and the payment Lambda)
resource "aws_security_group" "aurora" {
  name        = "${var.project}-aurora"
  description = "Aurora MySQL from the backend app subnets only"
  vpc_id      = data.aws_vpc.backend.id
  tags        = { Name = "${var.project}-aurora" }
}

resource "aws_vpc_security_group_ingress_rule" "aurora_from_app" {
  for_each = toset(local.app_cidrs)

  security_group_id = aws_security_group.aurora.id
  description       = "MySQL from app subnet ${each.value}"
  ip_protocol       = "tcp"
  from_port         = 3306
  to_port           = 3306
  cidr_ipv4         = each.value
}

resource "aws_rds_cluster" "aurora" {
  cluster_identifier = "${var.project}-aurora"
  engine             = "aurora-mysql"
  engine_mode        = "provisioned" # needed for Serverless v2
  engine_version     = data.aws_rds_engine_version.aurora.version_actual

  # Password from db.tf (our own secret: RDS-managed ones don't work with global databases)
  master_username            = var.db_username
  master_password_wo         = ephemeral.random_password.db.result
  master_password_wo_version = var.db_password_version

  db_subnet_group_name   = aws_db_subnet_group.aurora.name
  vpc_security_group_ids = [aws_security_group.aurora.id]
  storage_encrypted      = true

  # Capacity in ACUs (1 ACU = about 2 GB RAM). 0 = pauses when nobody is connected.
  serverlessv2_scaling_configuration {
    min_capacity             = var.aurora_min_acu
    max_capacity             = var.aurora_max_acu
    seconds_until_auto_pause = var.aurora_min_acu == 0 ? 300 : null
  }

  backup_retention_period = 1 # 1 day of backups

  # Built for runs that end with terraform destroy
  deletion_protection = false
  skip_final_snapshot = true
  apply_immediately   = true

  lifecycle {
    ignore_changes = [engine_version] # AWS upgrades minor versions itself
  }

  tags = { Name = "${var.project}-aurora" }
}

# The writer. Serverless v2 = instance class db.serverless
resource "aws_rds_cluster_instance" "writer" {
  identifier          = "${var.project}-aurora-1"
  cluster_identifier  = aws_rds_cluster.aurora.id
  engine              = aws_rds_cluster.aurora.engine
  engine_version      = aws_rds_cluster.aurora.engine_version
  instance_class      = "db.serverless"
  publicly_accessible = false

  auto_minor_version_upgrade = true
  apply_immediately          = true

  lifecycle {
    ignore_changes = [engine_version]
  }

  tags = { Name = "${var.project}-aurora-1" }
}
