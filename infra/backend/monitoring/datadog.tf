# Datadog Agent + Cluster Agent: metrics, logs and the Java tracer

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

      # Send every container's logs
      logs = {
        enabled             = true
        containerCollectAll = true
      }

      apm = {
        instrumentation = {
          enabled = true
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
              # Link log lines to traces
              { name = "DD_LOGS_INJECTION", value = "true" },
            ]
          }]
        }
      }

      # Not needed, keeps the agent small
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
