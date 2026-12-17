output "installed" {
  description = "Which tools run in the cluster."
  value = {
    tool            = local.tool
    cloudwatch_logs = var.cloudwatch_logs
  }
}

output "next_step" {
  description = "Pods only get the Java agent when they start."
  value       = local.tool == "none" ? "No monitoring tool chosen." : "Restart the services once: kubectl rollout restart deploy -n ${local.app_namespace}"
}
