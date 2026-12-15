# The six services on EKS: port, path (ALB rule), database and rule priority

locals {
  services = {
    auth-service = {
      port     = 8081
      path     = "/api/auth"
      database = "thangamart_auth"
      priority = 10
    }
    user-service = {
      port     = 8082
      path     = "/api/users"
      database = "thangamart_user"
      priority = 20
    }
    product-service = {
      port     = 8083
      path     = "/api/products"
      database = "thangamart_product"
      priority = 30
    }
    cart-service = {
      port     = 8084
      path     = "/api/cart"
      database = "thangamart_cart"
      priority = 40
    }
    order-service = {
      port     = 8085
      path     = "/api/orders"
      database = "thangamart_order"
      priority = 50
    }
    chat-service = {
      port     = 8087
      path     = "/api/chat"
      database = "thangamart_chat"
      priority = 70
    }
  }

  # Image tag from SSM
  image_tag = nonsensitive(data.aws_ssm_parameter.image_tag.value)

  # How pods call each other: Kubernetes Service names (same namespace).
  service_urls = {
    AUTH_SERVICE_URL    = "http://auth-service:8081/api/auth"
    USER_SERVICE_URL    = "http://user-service:8082/api/users"
    PRODUCT_SERVICE_URL = "http://product-service:8083/api/products"
    CART_SERVICE_URL    = "http://cart-service:8084/api/cart"
    ORDER_SERVICE_URL   = "http://order-service:8085/api/orders"
  }

  # The payment Lambda isn't in the cluster, so it can't use those names.
  # It calls the services through CloudFront instead (the ALB only lets
  # CloudFront in). /internal/ calls still need the INTERNAL_API_KEY.
  lambda_service_urls = {
    AUTH_SERVICE_URL    = "${local.public_api_url}/api/auth"
    USER_SERVICE_URL    = "${local.public_api_url}/api/users"
    PRODUCT_SERVICE_URL = "${local.public_api_url}/api/products"
    CART_SERVICE_URL    = "${local.public_api_url}/api/cart"
    ORDER_SERVICE_URL   = "${local.public_api_url}/api/orders"
  }
}
