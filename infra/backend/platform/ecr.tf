# ---------------------------------------------------------------------------
# ECR: a private Docker registry. ONE repository shared by all services; each
# image's tag says which service it is and which git commit it was built from:
#
#   ecommerce-backend:auth-service-3f2a91c
#   ecommerce-backend:product-service-3f2a91c
#
# GitHub Actions builds and pushes these; ECS pulls them when starting a task
# (through NAT + the free S3 endpoint). Repos themselves are free; you pay
# only for stored images ($0.10/GB-month), so one repo or six costs the same.
# Companies usually use one repo per service; one shared repo is simpler for
# a short test.
# ---------------------------------------------------------------------------

resource "aws_ecr_repository" "backend" {
  name = "${var.project}-backend"

  # IMMUTABLE: a tag can never be overwritten. "auth-service-3f2a91c" always
  # means exactly that build, so you know what's running and can roll back.
  image_tag_mutability = "IMMUTABLE"

  image_scanning_configuration {
    scan_on_push = true # free basic scan for known vulnerabilities (CVEs)
  }

  force_delete = true # let `terraform destroy` remove the repo even with images in it
}

# Clean-up rules: keep the newest 5 images PER SERVICE (matched by the tag
# prefix "auth-service-", ...), and drop untagged leftovers after 1 day.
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
