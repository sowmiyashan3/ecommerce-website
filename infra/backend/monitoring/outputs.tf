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

output "grafana_password" {
  description = "Grafana login (user admin). Read it with: terraform output -raw grafana_password, or kubectl get secret -n monitoring kube-prometheus-stack-grafana -o jsonpath='{.data.admin-password}' | base64 -d"
  value       = local.prom_enabled ? random_password.grafana[0].result : null
  sensitive   = true
}
