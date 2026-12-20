# Prometheus + Grafana (kube-prometheus-stack), reached with kubectl port-forward

resource "random_password" "grafana" {
  count   = local.prom_enabled ? 1 : 0
  length  = 20
  special = false
}

resource "helm_release" "prometheus" {
  count = local.prom_enabled ? 1 : 0

  name             = "kube-prometheus-stack"
  repository       = "oci://ghcr.io/prometheus-community/charts"
  chart            = "kube-prometheus-stack"
  version          = "96.9.1"
  namespace        = "monitoring"
  create_namespace = true

  values = [yamlencode({
    # Shorter names (Grafana keeps kube-prometheus-stack-grafana)
    fullnameOverride = "prom"

    alertmanager = { enabled = false }

    # AWS runs these on EKS, nothing to scrape
    kubeControllerManager = { enabled = false }
    kubeScheduler         = { enabled = false }
    kubeEtcd              = { enabled = false }
    kubeProxy             = { enabled = false }
    coreDns               = { enabled = false }

    # No Alertmanager, so skip those alert rules
    defaultRules = {
      rules = {
        alertmanager          = false
        etcd                  = false
        kubeControllerManager = false
        kubeSchedulerAlerting = false
        kubeProxy             = false
      }
    }

    prometheus = {
      prometheusSpec = {
        retention     = "2d"
        retentionSize = "4GB"
        resources = {
          requests = { cpu = "200m", memory = "768Mi" }
          limits   = { memory = "1536Mi" }
        }
        # Pick up monitors from any namespace
        podMonitorSelectorNilUsesHelmValues     = false
        serviceMonitorSelectorNilUsesHelmValues = false
        ruleSelectorNilUsesHelmValues           = false
      }

      # Scrape every ecommerce pod on its metrics port
      additionalPodMonitors = [{
        name = "ecommerce-services"
        namespaceSelector = {
          matchNames = [local.app_namespace]
        }
        selector = {
          matchLabels = { "app.kubernetes.io/part-of" = "ecommerce" }
        }
        podMetricsEndpoints = [{
          port     = "metrics"
          path     = "/actuator/prometheus"
          interval = "30s"
          relabelings = [{
            # application label for JVM dashboards
            sourceLabels = ["__meta_kubernetes_pod_label_app_kubernetes_io_name"]
            targetLabel  = "application"
          }]
        }]
      }]
    }

    grafana = {
      defaultDashboardsTimezone = "browser"
      persistence               = { enabled = false } # no disk, export dashboards as JSON
      resources = {
        requests = { cpu = "50m", memory = "192Mi" }
        limits   = { memory = "384Mi" }
      }
    }
  })]

  set_sensitive = [{
    name  = "grafana.adminPassword"
    value = random_password.grafana[0].result
  }]

  wait            = true
  timeout         = 900
  atomic          = true
  cleanup_on_fail = true

  depends_on = [terraform_data.checks]
}
