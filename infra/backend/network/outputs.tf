# Later layers find these by tags

output "vpc_id" {
  value = aws_vpc.main.id
}

output "availability_zones" {
  value = local.azs
}

output "public_subnet_ids" {
  description = "For the load balancer."
  value       = aws_subnet.public[*].id
}

output "app_subnet_ids" {
  description = "For ECS tasks and Lambdas (private, outbound internet via NAT)."
  value       = aws_subnet.app[*].id
}

output "data_subnet_ids" {
  description = "For RDS (isolated, no internet)."
  value       = aws_subnet.data[*].id
}

output "nat_public_ips" {
  description = "Every outbound call from the backend comes from one of these IPs."
  value       = aws_eip.nat[*].public_ip
}

output "peering_id" {
  description = "Standby region only: peering to the main VPC."
  value       = one(aws_vpc_peering_connection.primary[*].id)
}
