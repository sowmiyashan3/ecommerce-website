variable "region" {
  description = "AWS region for the topic, queues and Lambda."
  type        = string
  default     = "us-east-1"
}

variable "project" {
  description = "Prefix for resource names. Keep \"ecommerce\" so it matches the rest of infra/."
  type        = string
  default     = "ecommerce"
}

variable "sender_email" {
  description = "The From address of order confirmation emails. SES emails you a link; click it before emails can be sent. While SES is in sandbox mode, customers' addresses must be verified too (see README)."
  type        = string
}

variable "admin_alert_email" {
  description = "Optional. If set, this address gets a raw SNS email for every order (handy to watch orders come in). Leave empty for none."
  type        = string
  default     = ""
}
