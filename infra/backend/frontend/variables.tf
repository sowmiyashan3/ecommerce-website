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
