variable "region" {
  description = "AWS region. Must match the network and data layers."
  type        = string
  default     = "us-east-1"
}

variable "primary_region" {
  description = "Main region (Virginia). Any other region is the standby."
  type        = string
  default     = "us-east-1"
}

variable "dr_region" {
  description = "Standby region (GitHub variable DR_REGION). Set = secrets are copied there. Empty = one region only."
  type        = string
  default     = ""
}

variable "project" {
  description = "Prefix for resource names. Must stay \"ecommerce\": the GitHub role may only manage IAM roles starting with it."
  type        = string
  default     = "ecommerce"
}

variable "secrets_version" {
  description = "Bump this number (1 -> 2) and apply to generate NEW JWT and internal API key values. Running tasks keep the old ones until they restart."
  type        = number
  default     = 1
}

variable "alb_open_to_internet" {
  description = "false = only CloudFront can reach the load balancer (step 7). true = anyone (handy for testing the API directly)."
  type        = bool
  default     = false
}
