# Argo CD: runs in the cluster, watches the GitHub repo and keeps the
# cluster the same as git. The app it deploys is made in the services layer.

resource "helm_release" "argocd" {
  name             = "argocd"
  repository       = "https://argoproj.github.io/argo-helm"
  chart            = "argo-cd"
  version          = var.argocd_chart_version
  namespace        = "argocd"
  create_namespace = true

  values = [yamlencode({
    dex           = { enabled = false } # no SSO, login is the admin user
    notifications = { enabled = false } # no Slack/email from Argo CD
    configs = {
      cm = {
        "timeout.reconciliation" = "60s" # check git every minute (default 3 min)
      }
    }
  })]

  wait    = true
  timeout = 600
}
