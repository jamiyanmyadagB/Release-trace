provider "kubernetes" {
  config_path    = var.kubeconfig_path
  config_context = var.kube_context
}

module "release_trace" {
  source = "./modules/release-trace"

  namespace    = var.namespace
  environment  = var.environment
  api_image    = var.api_image
  worker_image = var.worker_image
  api_replicas    = var.api_replicas
  worker_replicas = var.worker_replicas

  database_url        = var.database_url
  postgres_username   = var.postgres_username
  postgres_password   = var.postgres_password
  rabbitmq_host       = var.rabbitmq_host
  rabbitmq_username   = var.rabbitmq_username
  rabbitmq_password   = var.rabbitmq_password
  jwt_signing_secret  = var.jwt_signing_secret
  github_webhook_secret = var.github_webhook_secret
  gitlab_webhook_token  = var.gitlab_webhook_token
  frontend_origin     = var.frontend_origin
  ingress_host        = var.ingress_host
}
