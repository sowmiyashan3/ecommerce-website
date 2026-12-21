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

variable "argocd_chart_version" {
  description = "Version of the argo-cd Helm chart (github.com/argoproj/argo-helm)."
  type        = string
  default     = "10.20.12" # Argo CD v3.6.6
}
