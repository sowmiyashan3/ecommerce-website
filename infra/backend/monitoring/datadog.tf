# ---------------------------------------------------------------------------
# Datadog: the "datadog" Helm chart, in namespace "datadog".
#
#   Agent (one per node)  node, pod, container metrics; every pod's log;
#                         receives traces from the Java tracer
#   Cluster Agent         cluster-wide data (deployments, events) and the
#                         admission webhook that injects the Java tracer
#
# APM ("Single Step Instrumentation"): when Datadog is the APM tool, every
# pod started in namespace "ecommerce" gets the dd-java-agent added by the
# Cluster Agent. No code or Dockerfile change. Each pod shows up as a service
# named after its app.kubernetes.io/name label (auth-service, ...).
#
# 14-day free trial; after that it's paid per host, so destroy this layer
# (or remove the key) when the trial ends.
# ---------------------------------------------------------------------------

resource "helm_release" "datadog" {
  count = local.datadog_enabled ? 1 : 0

  name             = "datadog"
  repository       = "https://helm.datadoghq.com"
  chart            = "datadog"
  version          = "3.286.1"
  namespace        = "datadog"
  create_namespace = true

  values = [yamlencode({
    datadog = {
      site        = coalesce(var.datadog_site, "datadoghq.com")
      clusterName = local.cluster_name
      tags        = ["env:${var.environment}", "project:${var.project}"]

      # Every container's stdout -> Datadog Logs.
      logs = {
        enabled             = true
        containerCollectAll = true
      }

      apm = {
        instrumentation = {
          enabled = local.apm == "datadog"
          targets = [{
            name = "ecommerce-java"
            namespaceSelector = {
              matchNames = [local.app_namespace]
            }
            ddTraceVersions = {
              java = "default" # the newest 1.x tracer
            }
            ddTraceConfigs = [
              { name = "DD_ENV", value = var.environment },
              {
                name = "DD_SERVICE"
                valueFrom = {
                  fieldRef = { fieldPath = "metadata.labels['app.kubernetes.io/name']" }
                }
              },
              # Join each request's log lines to its trace.
              { name = "DD_LOGS_INJECTION", value = "true" },
            ]
          }]
        }
      }

      # Not needed here; off keeps the agent small.
      processAgent = {
        processCollection = false
      }
    }

    clusterAgent = {
      enabled = true
    }
  })]

  set_sensitive = [{
    name  = "datadog.apiKey"
    value = var.datadog_api_key
  }]

  wait            = true
  timeout         = 600
  atomic          = true
  cleanup_on_fail = true

  depends_on = [terraform_data.checks]
}
