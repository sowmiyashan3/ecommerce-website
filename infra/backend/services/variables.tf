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
  description = "Browser origins allowed to call the API. Becomes the CloudFront address in the last step."
  type        = string
  default     = "http://localhost:3000"
}

variable "cookie_secure" {
  description = "Login cookie only over HTTPS. false while the API is plain HTTP on the load balancer; true once CloudFront adds HTTPS."
  type        = bool
  default     = false
}

variable "admin_emails" {
  description = "Comma-separated emails that become admins when they register."
  type        = string
  default     = ""
}

variable "bedrock_model_id" {
  description = "The Claude model chat-service calls on Amazon Bedrock (an inference profile ID: us. = runs in US regions only). Must support tool use."
  type        = string
  default     = "us.anthropic.claude-opus-5-5"
}

variable "bedrock_effort" {
  description = "Optional: low / medium / high. Lower = faster, cheaper chatbot answers. Empty = the model's default."
  type        = string
  default     = "low"
}
