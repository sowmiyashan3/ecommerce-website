variable "region" {
  description = "Region for the provider. Route 53 itself is global."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Name prefix for everything."
  type        = string
  default     = "ecommerce"
}

variable "domain_name" {
  description = "The domain bought at GoDaddy, without www or https://."
  type        = string
  default     = "thangamart.co.in"

  validation {
    condition     = can(regex("^([a-z0-9-]+\\.)+[a-z]{2,}$", var.domain_name)) && !startswith(var.domain_name, "www.")
    error_message = "Use the bare domain in lower case, like thangamart.co.in (no www, no https://)."
  }
}
