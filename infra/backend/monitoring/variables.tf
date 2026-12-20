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

# ---- New Relic --------------------------------------------------------------

variable "newrelic_license_key" {
  description = "New Relic INGEST - LICENSE key (API keys page in New Relic). Used when monitoring_tool picks New Relic. The workflow fills it from the GitHub secret NEW_RELIC_LICENSE_KEY."
  type        = string
  default     = ""
  sensitive   = true
}

# ---- Datadog ----------------------------------------------------------------

variable "datadog_api_key" {
  description = "Datadog API key (Organization Settings > API Keys). Used when monitoring_tool picks Datadog. The workflow fills it from the GitHub secret DATADOG_API_KEY."
  type        = string
  default     = ""
  sensitive   = true
}

variable "datadog_site" {
  description = "Your Datadog site, from the address you log in at: app.datadoghq.com = datadoghq.com, us5.datadoghq.com = us5.datadoghq.com, app.datadoghq.eu = datadoghq.eu. Empty = datadoghq.com. The workflow fills it from the GitHub variable DATADOG_SITE."
  type        = string
  default     = ""
}

# ---- Which tool runs --------------------------------------------------------

variable "monitoring_tool" {
  description = <<-EOT
    The ONE tool installed in the cluster, with everything it does (node and
    pod metrics, logs, Java APM). Both keys can stay in GitHub; only this one
    is used.
      auto       = New Relic if its key is set, else Datadog if its key is set
      newrelic / datadog
      prometheus = Prometheus + Grafana inside the cluster (no account, no key)
      none
    The workflow fills it from the GitHub variable MONITORING_TOOL.
  EOT
  type        = string
  default     = "auto"

  validation {
    condition     = contains(["", "auto", "newrelic", "datadog", "prometheus", "none"], var.monitoring_tool)
    error_message = "monitoring_tool must be auto, newrelic, datadog, prometheus or none."
  }
}

variable "environment" {
  description = "Environment tag both tools show (env:demo in Datadog, a label in New Relic)."
  type        = string
  default     = "demo"
}

# ---- CloudWatch Logs --------------------------------------------------------

variable "cloudwatch_logs" {
  description = "Ship every pod's logs to CloudWatch Logs (EKS add-on amazon-cloudwatch-observability, logs only). Needs no key."
  type        = bool
  default     = true
}

variable "cloudwatch_log_retention_days" {
  description = "How long CloudWatch keeps the logs. Short = cheap."
  type        = number
  default     = 7
}
