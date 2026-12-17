locals {
  newrelic_enabled = nonsensitive(var.newrelic_license_key != "")
  datadog_enabled  = nonsensitive(var.datadog_api_key != "")

  # "" (an unset GitHub variable) counts as auto.
  apm_choice = var.apm_tool == "" ? "auto" : var.apm_tool
  apm = (
    local.apm_choice != "auto" ? local.apm_choice :
    local.newrelic_enabled ? "newrelic" :
    local.datadog_enabled ? "datadog" : "none"
  )

  # The namespace our six services run in (services layer).
  app_namespace = var.project
  cluster_name  = data.aws_eks_cluster.main.name
}

# Fail early with a clear message instead of half-installing.
resource "terraform_data" "checks" {
  lifecycle {
    precondition {
      condition     = local.apm != "newrelic" || local.newrelic_enabled
      error_message = "apm_tool is newrelic but no New Relic license key is set (GitHub secret NEW_RELIC_LICENSE_KEY)."
    }
    precondition {
      condition     = local.apm != "datadog" || local.datadog_enabled
      error_message = "apm_tool is datadog but no Datadog API key is set (GitHub secret DATADOG_API_KEY)."
    }
  }
}
