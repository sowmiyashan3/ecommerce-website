# Use the CloudFront URL for CORS and cookies once the frontend exists
# (the frontend layer saves it in the main region, also read by the standby)

data "aws_ssm_parameters_by_path" "frontend" {
  region = var.primary_region
  path   = "/${var.project}/frontend"
}

locals {
  # These are just URLs, not secrets
  frontend_params = zipmap(data.aws_ssm_parameters_by_path.frontend.names, data.aws_ssm_parameters_by_path.frontend.values)
  site_url        = nonsensitive(lookup(local.frontend_params, "/${var.project}/frontend/url", ""))

  cors_allowed_origins = local.site_url != "" ? local.site_url : var.cors_allowed_origins
  cookie_secure        = local.site_url != "" ? true : var.cookie_secure

  # Where you (and the outputs) reach the API from your laptop.
  public_api_url = local.site_url != "" ? local.site_url : "http://${data.aws_lb.main.dns_name}"
}
