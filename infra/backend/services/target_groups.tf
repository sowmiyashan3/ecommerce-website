# ALB target group + path rule per service. Same as with ECS: only who fills in
# the targets changed (now EKS, through the TargetGroupBinding in the chart).

resource "aws_lb_target_group" "service" {
  for_each = local.services

  name        = substr("${var.project}-${trimsuffix(each.key, "-service")}", 0, 32)
  port        = each.value.port
  protocol    = "HTTP"
  vpc_id      = data.aws_vpc.backend.id
  target_type = "ip" # pods are registered by their private IP

  health_check {
    path                = "${each.value.path}/health"
    matcher             = "200"
    interval            = 15
    healthy_threshold   = 2
    unhealthy_threshold = 3
  }

  deregistration_delay = 30 # seconds to finish open requests before a pod is removed

  # EKS Auto Mode only manages target groups tagged with its cluster name.
  tags = { "eks:eks-cluster-name" = data.aws_eks_cluster.main.name }
}

resource "aws_lb_listener_rule" "service" {
  for_each = local.services

  listener_arn = data.aws_lb_listener.http.arn
  priority     = each.value.priority

  condition {
    path_pattern {
      values = [each.value.path, "${each.value.path}/*"]
    }
  }

  action {
    type             = "forward"
    target_group_arn = aws_lb_target_group.service[each.key].arn
  }
}
