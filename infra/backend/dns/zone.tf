# Route 53 zone for the GoDaddy domain (keep it, a new zone = new name servers)

resource "aws_route53_zone" "site" {
  name    = var.domain_name
  comment = "T-mart website (registered at GoDaddy)"
}
