variable "region" {
  description = "AWS region for the server."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefix for resource names. Must stay \"ecommerce\": the GitHub role from Step 1 may only manage IAM roles starting with it."
  type        = string
  default     = "ecommerce"
}

variable "instance_type" {
  description = "Server size. t3.micro (2 vCPU, 1 GB RAM) is plenty for nginx serving static files and is free-tier eligible."
  type        = string
  default     = "t3.micro"
}
