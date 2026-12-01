terraform {
  required_version = ">= 1.5.0"

  required_providers {
    null = {
      source  = "hashicorp/null"
      version = "~> 3.0"
    }
    # We avoid cloud providers (aws, azurerm, etc.) to prevent requiring
    # real credentials. Using only the 'null' provider which needs none.
  }

  # Use local backend for planning/validation without remote state
  # backend "local" { }
}