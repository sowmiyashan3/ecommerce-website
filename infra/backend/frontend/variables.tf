variable "region" {
  description = "AWS region of the bucket and the load balancer. CloudFront itself is global."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Name prefix for everything."
  type        = string
  default     = "ecommerce"
}

variable "dr_region" {
  description = "Standby region (GitHub variable DR_REGION). Set (with a domain) = /api/* goes to api-origin.<domain>, which fails over between regions (failover layer)."
  type        = string
  default     = ""
}

variable "price_class" {
  description = "Which CloudFront edge locations serve the site. PriceClass_100 = North America + Europe (cheapest); PriceClass_All adds India and the rest."
  type        = string
  default     = "PriceClass_100"
}

variable "domain_name" {
  description = "Custom domain (GitHub variable DOMAIN_NAME). Empty = only the cloudfront.net address."
  type        = string
  default     = ""

  validation {
    condition     = var.domain_name == "" || (can(regex("^([a-z0-9-]+\\.)+[a-z]{2,}$", var.domain_name)) && !startswith(var.domain_name, "www."))
    error_message = "Use the bare domain in lower case, like example.com (no www, no https://)."
  }
}
