variable "region" {
  description = "AWS region. Must match the network layer."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefix for resource names. Keep \"ecommerce\" so it matches the rest of infra/."
  type        = string
  default     = "ecommerce"
}

variable "db_instance_class" {
  description = "Database size. db.t4g.micro = 2 vCPU (burstable), 1 GB RAM. Enough for 7 small databases and a demo's traffic."
  type        = string
  default     = "db.t4g.micro"
}

variable "db_username" {
  description = "Admin user name. The password is generated during the run and kept only in Secrets Manager."
  type        = string
  default     = "thangamart"
}

variable "db_password_version" {
  description = "Raise by 1 to make a new database password."
  type        = number
  default     = 1
}

variable "aurora_mysql_version" {
  description = "Aurora MySQL major version; the newest release of it is used."
  type        = string
  default     = "8.4"
}

variable "aurora_min_acu" {
  description = "Smallest size in ACUs. 0 = pauses after 5 idle minutes (only storage is billed); 0.5 = always on, about $44/month."
  type        = number
  default     = 0
}

variable "aurora_max_acu" {
  description = "Largest size in ACUs it may scale up to."
  type        = number
  default     = 2
}
