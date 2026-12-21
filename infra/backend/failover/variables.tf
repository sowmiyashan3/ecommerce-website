variable "region" {
  description = "Main region (Virginia). This layer only runs there."
  type        = string
  default     = "us-east-1"
}

variable "primary_region" {
  description = "Main region, must equal region."
  type        = string
  default     = "us-east-1"
}

variable "dr_region" {
  description = "Standby region (GitHub variable DR_REGION)."
  type        = string

  validation {
    condition     = var.dr_region != ""
    error_message = "Set the GitHub variable DR_REGION (like us-east-2) first."
  }
}

variable "project" {
  description = "Prefix for resource names. Must stay \"ecommerce\"."
  type        = string
  default     = "ecommerce"
}

variable "domain_name" {
  description = "Your domain (GitHub variable DOMAIN_NAME). The API record api-origin.<domain> is made in its zone."
  type        = string

  validation {
    condition     = var.domain_name != ""
    error_message = "Set the GitHub variable DOMAIN_NAME first."
  }
}

variable "watched_service" {
  description = "Target group whose healthy pod count decides if the main region is up."
  type        = string
  default     = "product"
}

variable "auto_failover" {
  description = "true = the Lambda moves the database writer to the standby region by itself when the main region is down. false = DNS still fails over, the database stays."
  type        = bool
  default     = true
}
