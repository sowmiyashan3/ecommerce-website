# Which Terraform and which AWS provider version this folder needs.
terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }

  # No backend here, this state stays local (don't commit it)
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
