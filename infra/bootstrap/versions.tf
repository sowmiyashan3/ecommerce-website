# Which Terraform and which AWS provider version this folder needs.
terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }

  # No "backend" block here on purpose. This folder CREATES the S3 bucket that
  # every other folder stores its state in, so its own state has to live on your
  # laptop (terraform.tfstate). Don't delete that file, and don't commit it.
}

provider "aws" {
  region = var.region

  # Every resource gets these tags, so you can find them in the AWS console.
  default_tags {
    tags = {
      Project   = var.project
      ManagedBy = "terraform"
      Stack     = "bootstrap"
    }
  }
}
