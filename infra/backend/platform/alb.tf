# Public load balancer, routes /api/<service> to each service

resource "aws_lb" "main" {
  name               = "${var.project}-alb"
  load_balancer_type = "application"
  internal           = false
  subnets            = data.aws_subnets.public.ids
  security_groups    = concat([aws_security_group.alb.id], aws_security_group.alb_health[*].id)

  idle_timeout               = 120   # chatbot replies can be slow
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
