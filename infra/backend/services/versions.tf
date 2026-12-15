terraform {
  required_version = ">= 1.10"

  required_providers {
    # Installs the Kubernetes chart in k8s/ecommerce-backend (kubernetes.tf).
    helm = {
      source  = "hashicorp/helm"
      version = "~> 3.0"
    }
    aws = {
      source  = "hashicorp/aws"
      version = "~> 6.0"
    }
    # time_sleep in payment.tf: wait for new IAM permissions to spread.
    time = {
      source  = "hashicorp/time"
      version = "~> 0.13"
    }
  }

  backend "s3" {
    key          = "backend/services/terraform.tfstate"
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
      Stack     = "backend-services"
    }
  }
}
