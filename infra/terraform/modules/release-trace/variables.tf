variable "namespace" { type = string }
variable "environment" { type = string }
variable "api_image" { type = string }
variable "worker_image" { type = string }
variable "api_replicas" { type = number }
variable "worker_replicas" { type = number }
variable "database_url" {
  type      = string
  sensitive = true
}
variable "postgres_username" {
  type      = string
  sensitive = true
}
variable "postgres_password" {
  type      = string
  sensitive = true
}
variable "rabbitmq_host" { type = string }
variable "rabbitmq_username" {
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
variable "github_webhook_secret" {
  type      = string
  sensitive = true
  default   = ""
}
variable "gitlab_webhook_token" {
  type      = string
  sensitive = true
  default   = ""
}
variable "frontend_origin" { type = string }
variable "ingress_host" {
  type    = string
  default = ""
}
