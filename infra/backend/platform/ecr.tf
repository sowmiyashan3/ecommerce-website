# One ECR repo for all services, tag is <service>-<git sha>

resource "aws_ecr_repository" "backend" {
  name = "${var.project}-backend"

  # Tags can't be overwritten
  image_tag_mutability = "IMMUTABLE"

  image_scanning_configuration {
    scan_on_push = true # free vulnerability scan
  }

  force_delete = true # let destroy delete it with images inside
}

# Keep the last 5 images per service, drop untagged ones after a day
resource "aws_ecr_lifecycle_policy" "backend" {
  repository = aws_ecr_repository.backend.name

  policy = jsonencode({
    rules = concat(
      [for i, svc in sort(keys(local.services)) : {
        rulePriority = i + 1
        description  = "Keep the last 5 ${svc} images"
        selection = {
          tagStatus     = "tagged"
          tagPrefixList = ["${svc}-"]
          countType     = "imageCountMoreThan"
          countNumber   = 5
        }
        action = { type = "expire" }
      }],
      [{
        rulePriority = 100
        description  = "Remove untagged images"
        selection = {
          tagStatus   = "untagged"
          countType   = "sinceImagePushed"
          countUnit   = "days"
          countNumber = 1
        }
        action = { type = "expire" }
      }]
    )
  })
}
