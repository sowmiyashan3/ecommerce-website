# ---------------------------------------------------------------------------
# Application Load Balancer: the single front door to the whole backend, and
# the "API gateway". It reads the URL path and forwards to the right service:
#
#   http://<alb>/api/auth/...      -> auth-service     (rules added in step 4)
#   http://<alb>/api/products/...  -> product-service
#   anything else                  -> 404 (the default below)
#
# It lives in the public subnets (so it gets public IPs); the services behind
# it stay in the private app subnets.
# HTTP only: HTTPS needs a certificate, and a certificate needs a domain.
# CloudFront will add HTTPS in front of it in the last step.
# ---------------------------------------------------------------------------

resource "aws_lb" "main" {
  name               = "${var.project}-alb"
  load_balancer_type = "application"
  internal           = false
  subnets            = data.aws_subnets.public.ids
  security_groups    = [aws_security_group.alb.id]

  idle_timeout               = 120   # seconds; chatbot replies can take a while
  drop_invalid_header_fields = true  # security best practice
  enable_deletion_protection = false # true in production; false for a clean destroy
}

resource "aws_lb_listener" "http" {
  load_balancer_arn = aws_lb.main.arn
  port              = 80
  protocol          = "HTTP"

  default_action {
    type = "fixed-response"

    fixed_response {
      content_type = "application/json"
      status_code  = "404"
      message_body = jsonencode({ error = "No such API route" })
    }
  }
}
