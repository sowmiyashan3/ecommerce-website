# New Relic agents (nri-bundle): metrics, logs, events and the Java agent operator

resource "helm_release" "newrelic" {
  count = local.newrelic_enabled ? 1 : 0

  name             = "newrelic-bundle"
  repository       = "https://helm-charts.newrelic.com"
  chart            = "nri-bundle"
  version          = "9.0.5"
  namespace        = "newrelic"
  create_namespace = true

  values = [yamlencode({
    global = {
      cluster     = local.cluster_name
      lowDataMode = true
      customAttributes = {
        environment = var.environment
      }
    }
    newrelic-infrastructure = {
      enabled    = true
      privileged = true # needed for node metrics
    }
    nri-metadata-injection = { enabled = true }
    kube-state-metrics     = { enabled = true }
    nri-kube-events        = { enabled = true }
    newrelic-logging       = { enabled = true }
    k8s-agents-operator    = { enabled = true }
  })]

  # Key passed separately so it stays hidden in plans
  set_sensitive = [{
    name  = "global.licenseKey"
    value = var.newrelic_license_key
  }]

  wait            = true
  timeout         = 600
  atomic          = true
  cleanup_on_fail = true

  depends_on = [terraform_data.checks]
}

# Tells the operator which pods get the Java agent (separate release, needs the CRD first)
resource "helm_release" "newrelic_apm" {
  count = local.newrelic_enabled ? 1 : 0

  name      = "newrelic-apm"
  chart     = "${path.module}/../../../k8s/newrelic-apm"
  namespace = "newrelic"

  values = [yamlencode({
    appNamespace = local.app_namespace
  })]

  wait   = true
  atomic = true

  depends_on = [helm_release.newrelic]
}
