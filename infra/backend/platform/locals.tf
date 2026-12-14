# ECS services with their port and path (payment is a Lambda)
locals {
  services = {
    auth-service    = { port = 8081, path = "/api/auth" }
    user-service    = { port = 8082, path = "/api/users" }
    product-service = { port = 8083, path = "/api/products" }
    cart-service    = { port = 8084, path = "/api/cart" }
    order-service   = { port = 8085, path = "/api/orders" }
    chat-service    = { port = 8087, path = "/api/chat" }
  }

  # Every service port falls in this range.
  port_from = 8081
  port_to   = 8087
}
