# Aurora MySQL Serverless v2: one cluster, each service makes its own database in it.
# With dr_region set it becomes a global database:
#   main region   = writer (the cluster below)
#   standby region = read-only copy, same file run with region = standby (global.tf)

locals {
  is_primary = var.region == var.primary_region
  global_on  = var.dr_region != ""

  # Global databases can't pause
  min_acu = local.global_on ? max(var.aurora_min_acu, 0.5) : var.aurora_min_acu
}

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
  engine_version     = local.is_primary ? data.aws_rds_engine_version.aurora.version_actual : data.aws_rds_global_cluster.main[0].engine_version

  # Main region: our own secret (db_secret.tf). Standby: copied from the main one.
  master_username            = local.is_primary ? var.db_username : null
  master_password_wo         = local.is_primary ? ephemeral.random_password.db.result : null
  master_password_wo_version = local.is_primary ? var.db_password_version : null

  # Standby only: join the global database
  global_cluster_identifier = local.is_primary ? null : "${var.project}-global"
  kms_key_id                = local.is_primary ? null : data.aws_kms_alias.rds[0].target_key_arn

  db_subnet_group_name   = aws_db_subnet_group.aurora.name
  vpc_security_group_ids = [aws_security_group.aurora.id]
  storage_encrypted      = true

  # Capacity in ACUs (1 ACU = about 2 GB RAM). 0 = pauses when nobody is connected.
  serverlessv2_scaling_configuration {
    min_capacity             = local.min_acu
    max_capacity             = var.aurora_max_acu
    seconds_until_auto_pause = local.min_acu == 0 ? 300 : null
  }

  backup_retention_period = 1 # 1 day of backups

  # Built for runs that end with terraform destroy
  deletion_protection = false
  skip_final_snapshot = true
  apply_immediately   = true

  lifecycle {
    # AWS upgrades minor versions itself; global membership is set in global.tf
    ignore_changes = [engine_version, global_cluster_identifier, replication_source_identifier]
  }

  tags = { Name = "${var.project}-aurora" }
}

# The writer (a reader in the standby region). Serverless v2 = db.serverless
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
