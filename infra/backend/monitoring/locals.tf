locals {
  has_newrelic_key = nonsensitive(var.newrelic_license_key != "")
  has_datadog_key  = nonsensitive(var.datadog_api_key != "")

  # Empty GitHub variable counts as auto
  tool_choice = var.monitoring_tool == "" ? "auto" : var.monitoring_tool
  tool = (
    local.tool_choice != "auto" ? local.tool_choice :
    local.has_newrelic_key ? "newrelic" :
    local.has_datadog_key ? "datadog" : "none"
  )

  newrelic_enabled = local.tool == "newrelic"
  datadog_enabled  = local.tool == "datadog"
  prom_enabled     = local.tool == "prometheus"

  # Namespace of the six services
  app_namespace = var.project
  cluster_name  = data.aws_eks_cluster.main.name
}

# Fail early if the chosen tool has no key
resource "terraform_data" "checks" {
  lifecycle {
    precondition {
      condition     = local.tool != "newrelic" || local.has_newrelic_key
      error_message = "monitoring_tool is newrelic but no New Relic license key is set (GitHub secret NEW_RELIC_LICENSE_KEY)."
    }
    precondition {
      condition     = local.tool != "datadog" || local.has_datadog_key
      error_message = "monitoring_tool is datadog but no Datadog API key is set (GitHub secret DATADOG_API_KEY)."
    }
  }
}
