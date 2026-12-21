{{/* Labels shared by everything for one service. */}}
{{- define "svc.labels" -}}
app.kubernetes.io/name: {{ .name }}
app.kubernetes.io/part-of: ecommerce
{{- end -}}
