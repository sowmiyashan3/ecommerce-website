terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    # Zips the email Lambda's Python file.
    archive = {
      source  = "hashicorp/archive"
      version = "~> 2.7"
    }
  }

  # Same state bucket as the other backend layers, its own file inside it:
  #   terraform init -backend-config="bucket=ecommerce-tfstate-<account id>"
  backend "s3" {
    key          = "backend/events/terraform.tfstate"
    region       = "us-east-1"
    use_lockfile = true
    encrypt      = true
  }
}

provider "aws" {
  region = var.region

  default_tags {
    tags = {
      Project   = var.project
      ManagedBy = "terraform"
      Stack     = "backend-events"
    }
  }
}
