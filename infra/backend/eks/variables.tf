variable "region" {
  description = "AWS region. Must match the other layers."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefix for resource names. Must stay \"ecommerce\"."
  type        = string
  default     = "ecommerce"
}

variable "kubernetes_version" {
  description = "Kubernetes version of the cluster. 1.37 is the newest on EKS (standard support until Dec 2027)."
  type        = string
  default     = "1.37"
}

variable "admin_user_arn" {
  description = "Your IAM user's ARN (aws sts get-caller-identity), so kubectl works from your laptop. The workflows fill it from the GitHub variable EKS_ADMIN_ARN. Empty = only GitHub Actions can use the cluster."
  type        = string
  default     = ""
}
