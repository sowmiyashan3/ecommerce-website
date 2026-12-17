# ---------------------------------------------------------------------------
# New Relic: the "nri-bundle" Helm chart, in namespace "newrelic".
#
#   newrelic-infrastructure  one agent per node: node, pod, container CPU/memory
#   kube-state-metrics       Kubernetes objects: deployments, restarts, pending pods
#   nri-kube-events          Kubernetes events ("Back-off restarting", "OOMKilled")
#   nri-metadata-injection   adds pod/namespace names to APM data
#   newrelic-logging         Fluent Bit on each node: every pod's log -> New Relic Logs
#   k8s-agents-operator      (only when New Relic does APM) puts the Java agent
#                            into our pods when they start: no code or Dockerfile change
#
# Free tier: 100 GB of data a month and one full user. lowDataMode keeps
# the volume down (metrics every 30s instead of 15s).
# ---------------------------------------------------------------------------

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
      privileged = true # needed to read node-level metrics (CPU, disk, network)
    }
    nri-metadata-injection = { enabled = true }
    kube-state-metrics     = { enabled = true }
    nri-kube-events        = { enabled = true }
    newrelic-logging       = { enabled = true }
    k8s-agents-operator    = { enabled = local.apm == "newrelic" }
  })]

  # The license key goes in separately, so it never shows in plans.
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

# Tells the operator WHICH pods get the Java agent: every pod in namespace
# "ecommerce". It's a tiny local chart (k8s/newrelic-apm) and a separate
# release, because its kind (Instrumentation) only exists once the bundle
# above has installed the operator.
resource "helm_release" "newrelic_apm" {
  count = local.apm == "newrelic" ? 1 : 0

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
