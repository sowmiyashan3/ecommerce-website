variable "region" {
  description = "AWS region. Must match the other layers."
  type        = string
  default     = "us-east-1"
}

variable "primary_region" {
  description = "Main region (Virginia). In any other region, IAM role names get the region added (IAM names are global)."
  type        = string
  default     = "us-east-1"
}

variable "dr_region" {
  description = "Standby region (GitHub variable DR_REGION). Set = services connect to the global database's writer endpoint, which follows a failover."
  type        = string
  default     = ""
}

variable "project" {
  description = "Prefix for resource names. Must stay \"ecommerce\"."
  type        = string
  default     = "ecommerce"
}

variable "replicas" {
  description = "How many pods of each service to run. 1 is enough for testing; a company runs at least 2, spread over AZs."
  type        = number
  default     = 1
}

variable "cors_allowed_origins" {
  description = "Browser origins allowed to call the API. Ignored once the frontend layer exists (its CloudFront address is used)."
  type        = string
  default     = "http://localhost:3000"
}

variable "cookie_secure" {
  description = "Login cookie only over HTTPS. Ignored (always true) once the frontend layer exists."
  type        = bool
  default     = false
}

variable "admin_emails" {
  description = "Comma-separated emails that become admins when they register."
  type        = string
  default     = ""
}

variable "bedrock_model_id" {
  description = "The Claude model chat-service calls on Amazon Bedrock (an inference profile ID: us. = runs in US regions only). Must support tool use. Empty = the default in pod_identity.tf. The workflows fill it from the GitHub variable BEDROCK_MODEL_ID."
  type        = string
  default     = ""
}

variable "bedrock_effort" {
  description = "Optional, Claude only: low / medium / high. Lower = faster, cheaper chatbot answers. Empty = the model's default (not sent)."
  type        = string
  default     = ""
}

variable "git_repo_url" {
  description = "Git repo Argo CD reads the chart and image tag from."
  type        = string
  default     = "https://github.com/sowmiyashan3/ecommerce-website.git"
}

variable "deploy_branch" {
  description = "Branch Argo CD deploys: the last deployed commit + image-tag.yaml (written by the deploy workflow)."
  type        = string
  default     = "deploy"
}

locals {
  # IAM names are global, so the standby region adds its name
  suffix = var.region == var.primary_region ? "" : "-${var.region}"
}
