output "installed" {
  description = "Which tools run in the cluster."
  value = {
    newrelic        = local.newrelic_enabled
    datadog         = local.datadog_enabled
    apm             = local.apm
    cloudwatch_logs = var.cloudwatch_logs
  }
}

output "next_step" {
  description = "Pods only get the Java agent when they start."
  value       = local.apm == "none" ? "No APM tool chosen." : "Restart the services once: kubectl rollout restart deploy -n ${local.app_namespace}"
}
