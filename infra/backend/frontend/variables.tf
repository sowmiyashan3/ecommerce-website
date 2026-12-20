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

variable "price_class" {
  description = "Which CloudFront edge locations serve the site. PriceClass_100 = North America + Europe (cheapest); PriceClass_All adds India and the rest."
  type        = string
  default     = "PriceClass_100"
}

variable "site_domain" {
  description = "Custom domain for the site (GitHub variable DOMAIN_NAME), like thangamart.co.in. Empty = only the cloudfront.net address. Set it only after GoDaddy points at Route 53 (dns layer)."
  type        = string
  default     = ""

  validation {
    condition     = var.site_domain == "" || (can(regex("^([a-z0-9-]+\\.)+[a-z]{2,}$", var.site_domain)) && !startswith(var.site_domain, "www."))
    error_message = "Use the bare domain in lower case, like thangamart.co.in (no www, no https://)."
  }
}
