terraform {
  required_version = ">= 1.10"

  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
  }

  # Same state bucket as infra/frontend, its own file inside it. Every backend
  # layer gets its own key (backend/network, backend/data, ...) so each one can
  # be planned, applied and destroyed on its own.
  #   terraform init -backend-config="bucket=ecommerce-tfstate-<account id>"
  backend "s3" {
    key          = "backend/network/terraform.tfstate"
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
      Stack     = "backend-network"
    }
  }
}
