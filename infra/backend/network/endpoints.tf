# ---------------------------------------------------------------------------
# Gateway VPC endpoints: free private shortcuts to S3 and DynamoDB.
#
# Without them, a private task reaching S3 or DynamoDB goes through the NAT
# gateway and you pay $0.045 per GB. With them, the route table sends that
# traffic straight to the AWS service inside Amazon's network. Free, faster,
# and the traffic never touches the internet.
#
# Why S3 matters for us: when ECS pulls a Docker image from ECR, the image
# layers are actually downloaded from S3. DynamoDB will hold OrderStatus.
#
# (ECR, Secrets Manager and CloudWatch Logs also have "interface" endpoints,
# but those cost ~$0.01/hour per AZ each, so for a 3-day run NAT is cheaper.)
# ---------------------------------------------------------------------------

resource "aws_vpc_endpoint" "s3" {
  vpc_id            = aws_vpc.main.id
  service_name      = "com.amazonaws.${var.region}.s3"
  vpc_endpoint_type = "Gateway"
  route_table_ids   = aws_route_table.app[*].id

  tags = { Name = "${var.project}-backend-s3" }
}

resource "aws_vpc_endpoint" "dynamodb" {
  vpc_id            = aws_vpc.main.id
  service_name      = "com.amazonaws.${var.region}.dynamodb"
  vpc_endpoint_type = "Gateway"
  route_table_ids   = aws_route_table.app[*].id

  tags = { Name = "${var.project}-backend-dynamodb" }
}
