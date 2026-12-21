# ---------------------------------------------------------------------------
# Firewall between the load balancer and the pods.
#
# Auto Mode nodes (and so our pods) wear the cluster security group that EKS
# created. The load balancer may send to the service ports there:
#
#   [ecommerce-alb] ──8081-8087──▶ [eks cluster SG] (pods)
#
# The database already allows 3306 from the app subnets, where pods live.
# ---------------------------------------------------------------------------

locals {
  cluster_sg_id = aws_eks_cluster.main.vpc_config[0].cluster_security_group_id
}

resource "aws_vpc_security_group_ingress_rule" "pods_from_alb" {
  security_group_id            = local.cluster_sg_id
  description                  = "Service ports from the load balancer"
  ip_protocol                  = "tcp"
  from_port                    = 8081
  to_port                      = 8087
  referenced_security_group_id = data.aws_security_group.alb.id
}

resource "aws_vpc_security_group_egress_rule" "alb_to_pods" {
  security_group_id            = data.aws_security_group.alb.id
  description                  = "To EKS pods"
  ip_protocol                  = "tcp"
  from_port                    = 8081
  to_port                      = 8087
  referenced_security_group_id = local.cluster_sg_id
}
