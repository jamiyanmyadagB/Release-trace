variable "kubeconfig_path" {
  description = "Path to the kubeconfig file used for planning."
  type        = string
  default     = "~/.kube/config"
}

variable "kube_context" {
  description = "Kubeconfig context to target. Never point this at a shared cluster without approval."
  type        = string
  default     = "docker-desktop"
}

variable "namespace" {
  description = "Namespace that holds the Release-Trace workloads."
  type        = string
  default     = "release-trace"
}

variable "environment" {
  description = "Environment label applied to every resource."
  type        = string
  default     = "dev"
}

variable "api_image" {
  description = "Fully qualified API image reference (registry/repo:tag@digest)."
  type        = string
}

variable "worker_image" {
  description = "Fully qualified worker image reference."
  type        = string
}

variable "frontend_image" {
  description = "Fully qualified frontend image reference."
  type        = string
  default     = ""
}

variable "api_replicas" {
  description = "API replica count."
  type        = number
  default     = 2
}

variable "worker_replicas" {
  description = "Worker replica count."
  type        = number
  default     = 1
}

variable "database_url" {
  description = "JDBC URL for PostgreSQL, e.g. jdbc:postgresql://postgres:5432/releasetrace"
  type        = string
  sensitive   = true
}

variable "postgres_username" {
  type      = string
  default   = "releasetrace"
  sensitive = true
}

variable "postgres_password" {
  type      = string
  sensitive = true
}

variable "rabbitmq_host" {
  type    = string
  default = "rabbitmq"
}

variable "rabbitmq_username" {
  type      = string
  default   = "releasetrace"
  sensitive = true
}

variable "rabbitmq_password" {
  type      = string
  sensitive = true
}

variable "jwt_signing_secret" {
  description = "Base64-encoded 32-byte JWT signing key. Inject via TF_VAR_jwt_signing_secret; never commit it."
  type        = string
  sensitive   = true
}

variable "github_webhook_secret" {
  type      = string
  default   = ""
  sensitive = true
}

variable "gitlab_webhook_token" {
  type      = string
  default   = ""
  sensitive = true
}

variable "frontend_origin" {
  type    = string
  default = "http://localhost:5173"
}

variable "ingress_host" {
  description = "Optional ingress host. Leave empty to skip ingress creation."
  type        = string
  default     = ""
}
