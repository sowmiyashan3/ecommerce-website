output "website_url" {
  description = "Open this in your browser."
  value       = "http://${aws_eip.web.public_ip}"
}

output "public_dns" {
  description = "The same server, by name instead of IP."
  value       = "http://${aws_eip.web.public_dns}"
}

output "instance_id" {
  description = "Used by the deploy workflow in Step 4, and to find the server in the console."
  value       = aws_instance.web.id
}
