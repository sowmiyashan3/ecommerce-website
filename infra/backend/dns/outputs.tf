output "name_servers" {
  description = "Put these 4 in GoDaddy: Domain > DNS > Nameservers > Change > I'll use my own nameservers."
  value       = aws_route53_zone.site.name_servers
}

output "zone_id" {
  value = aws_route53_zone.site.zone_id
}
