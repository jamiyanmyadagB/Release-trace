terraform {
  required_version = ">= 1.6.0"

  required_providers {
    kubernetes = {
      source  = "hashicorp/kubernetes"
      version = "~> 2.33"
    }
  }

  # A local backend keeps `terraform plan` offline-friendly. Swap this block for
  # the team's remote backend before any shared environment is planned.
  backend "local" {}
}
