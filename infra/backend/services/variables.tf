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

variable "desired_count" {
  description = "How many copies (tasks) of each service to run. 1 is enough for testing; a company runs at least 2, one per AZ."
  type        = number
  default     = 1
}

variable "use_fargate_spot" {
  description = "true = run on Fargate Spot (~70% cheaper, but AWS may stop a task with 2 minutes' warning; ECS then starts a new one)."
  type        = bool
  default     = false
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
  description = "The Claude model chat-service calls on Amazon Bedrock (an inference profile ID: us. = runs in US regions only). Must support tool use. Empty = the default in aws_access.tf. The workflows fill it from the GitHub variable BEDROCK_MODEL_ID."
  type        = string
  default     = ""
}

variable "bedrock_effort" {
  description = "Optional, Claude only: low / medium / high. Lower = faster, cheaper chatbot answers. Empty = the model's default (not sent)."
  type        = string
  default     = ""
}
