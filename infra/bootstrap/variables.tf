variable "region" {
  description = "AWS region for everything (us-east-1 is N. Virginia)."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Short name used as a prefix for resource names."
  type        = string
  default     = "ecommerce"
}

variable "github_repo" {
  description = "The only GitHub repository allowed to use the deploy role (owner/name)."
  type        = string
  default     = "sowmiyashan3/ecommerce-website"
}

variable "create_github_oidc_provider" {
  description = "Set to false if your AWS account already has the token.actions.githubusercontent.com provider (an account can only have one)."
  type        = bool
  default     = true
}
