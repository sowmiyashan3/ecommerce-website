# ECS services with port, path, database and size

locals {
  services = {
    auth-service = {
      port     = 8081
      path     = "/api/auth"
      database = "thangamart_auth"
      priority = 10
      cpu      = 512
      memory   = 1024
    }
    user-service = {
      port     = 8082
      path     = "/api/users"
      database = "thangamart_user"
      priority = 20
      cpu      = 512
      memory   = 1024
    }
    product-service = {
      port     = 8083
      path     = "/api/products"
      database = "thangamart_product"
      priority = 30
      cpu      = 512
      memory   = 1024
    }
    cart-service = {
      port     = 8084
      path     = "/api/cart"
      database = "thangamart_cart"
      priority = 40
      cpu      = 512
      memory   = 1024
    }
    order-service = {
      port     = 8085
      path     = "/api/orders"
      database = "thangamart_order"
      priority = 50
      cpu      = 512
      memory   = 1024
    }
    chat-service = {
      port     = 8087
      path     = "/api/chat"
      database = "thangamart_chat"
      priority = 70
      cpu      = 512
      memory   = 1024
    }
  }

  # Image tag from SSM
  image_tag = nonsensitive(data.aws_ssm_parameter.image_tag.value)

  # Internal URLs of all services
  service_urls = {
    AUTH_SERVICE_URL    = "http://auth-service.${var.project}.local:8081/api/auth"
    USER_SERVICE_URL    = "http://user-service.${var.project}.local:8082/api/users"
    PRODUCT_SERVICE_URL = "http://product-service.${var.project}.local:8083/api/products"
    CART_SERVICE_URL    = "http://cart-service.${var.project}.local:8084/api/cart"
    ORDER_SERVICE_URL   = "http://order-service.${var.project}.local:8085/api/orders"
  }
}
