output "argocd_ui" {
  description = "How to open the Argo CD UI from your laptop."
  value       = "kubectl port-forward svc/argocd-server -n argocd 8443:443, then https://localhost:8443 (user admin)"
}

output "argocd_password" {
  description = "Command that prints the admin password."
  value       = "kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath='{.data.password}' | base64 -d; echo"
}
