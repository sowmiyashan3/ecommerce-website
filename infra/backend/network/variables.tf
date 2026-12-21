variable "region" {
  description = "AWS region for the backend network."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefix for resource names. Keep \"ecommerce\" so it matches the rest of infra/ and the GitHub role's IAM limits."
  type        = string
  default     = "ecommerce"
}

variable "vpc_cidr" {
  description = "Address range of the backend VPC. 10.1.x.x so it never overlaps the frontend VPC (10.0.x.x), in case we ever connect the two."
  type        = string
  default     = "10.1.0.0/16"
}

variable "primary_region" {
  description = "Main region (Virginia). The other region is the standby."
  type        = string
  default     = "us-east-1"
}

variable "dr_vpc_cidr" {
  description = "Address range of the standby region's VPC (must not overlap the main one)."
  type        = string
  default     = "10.2.0.0/16"
}

variable "nat_gateway_per_az" {
  description = "false = one shared NAT gateway in AZ a (your choice: cheaper, fine for a short run). true = one NAT per AZ, what companies run in production so an AZ outage can't cut the other AZ off from the internet."
  type        = bool
  default     = false
}
