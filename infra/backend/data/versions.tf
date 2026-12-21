terraform {
  required_version = ">= 1.11" # write-only password

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    # Generates the database password
    random = {
      source  = "hashicorp/random"
      version = "~> 3.7"
    }
  }

  # State goes in the shared bucket, one key per layer
  backend "s3" {
    key          = "backend/data/terraform.tfstate"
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
      Stack     = "backend-data"
    }
  }
}
