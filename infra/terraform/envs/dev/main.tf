# Dev environment entrypoint.
#
#   cd infra/terraform/envs/dev
#   cp terraform.tfvars.example terraform.tfvars   # then edit it; it is ignored by git
#   terraform init
#   terraform validate
#   terraform plan        # NEVER run terraform apply without explicit approval
#
# Secrets are supplied through TF_VAR_* environment variables, not the tfvars
# file, so they never land in the working tree.

terraform {
  required_version = ">= 1.6.0"
}

module "release_trace" {
  source = "../../"

  kube_context = "docker-desktop"
  namespace    = "release-trace-dev"
  environment  = "dev"

  api_image    = "ghcr.io/example/release-trace-api:dev"
  worker_image = "ghcr.io/example/release-trace-worker:dev"

  api_replicas    = 1
  worker_replicas = 1

  database_url      = "jdbc:postgresql://postgres:5432/releasetrace"
  postgres_username = "releasetrace"
  postgres_password = var.postgres_password
  rabbitmq_host     = "rabbitmq"
  rabbitmq_username = "releasetrace"
  rabbitmq_password = var.rabbitmq_password
  jwt_signing_secret = var.jwt_signing_secret
  frontend_origin    = "http://localhost:5173"
}

variable "postgres_password" {
  type      = string
  sensitive = true
}

variable "rabbitmq_password" {
  type      = string
  sensitive = true
}

variable "jwt_signing_secret" {
  type      = string
  sensitive = true
}

output "namespace" {
  value = module.release_trace.namespace
}
