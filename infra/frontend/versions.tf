terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }

  # Where this stack keeps its state: the S3 bucket you created in Step 1.
  # The bucket name is left out on purpose (it contains your account id), so
  # you pass it when you run init:
  #   terraform init -backend-config="bucket=ecommerce-tfstate-<account id>"
  backend "s3" {
    key          = "frontend/terraform.tfstate" # the file's path inside the bucket
    region       = "us-east-1"                  # region of the state BUCKET
    use_lockfile = true                         # stops two applies running at once
    encrypt      = true
  }
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project   = var.project
      ManagedBy = "terraform"
      Stack     = "frontend"
    }
  }
}
