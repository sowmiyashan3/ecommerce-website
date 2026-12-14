# ---------------------------------------------------------------------------
# Step 7: once the frontend layer exists, the API is reached through
# CloudFront over HTTPS. Then:
#   - the login cookie is sent over HTTPS only (COOKIE_SECURE=true)
#   - CORS allows the CloudFront address
#   - the outputs below point at CloudFront (the ALB only lets CloudFront in)
# The frontend layer writes its address to SSM (/ecommerce/frontend/url).
# Reading "by path" returns nothing (instead of failing) before that layer
# exists, so the variables' defaults are used until then.
# ---------------------------------------------------------------------------

data "aws_ssm_parameters_by_path" "frontend" {
  path = "/${var.project}/frontend"
}

locals {
  # Terraform marks every value from this data source as secret; these are
  # plain addresses, so nonsensitive() lets them show in plans and outputs.
  frontend_params = zipmap(data.aws_ssm_parameters_by_path.frontend.names, data.aws_ssm_parameters_by_path.frontend.values)
  site_url        = nonsensitive(lookup(local.frontend_params, "/${var.project}/frontend/url", ""))

  cors_allowed_origins = local.site_url != "" ? local.site_url : var.cors_allowed_origins
  cookie_secure        = local.site_url != "" ? true : var.cookie_secure

  # Where you (and the outputs) reach the API from your laptop.
  public_api_url = local.site_url != "" ? local.site_url : "http://${data.aws_lb.main.dns_name}"
}
