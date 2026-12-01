# Environment variables matching docker-compose.yml for release-trace local infrastructure

variable "POSTGRES_USER" {
  description = "PostgreSQL user (matches docker-compose POSTGRES_USER)"
  default     = "releasetrace"
}

variable "POSTGRES_PASSWORD" {
  description = "PostgreSQL password (matches docker-compose POSTGRES_PASSWORD)"
  default     = "devpassword"
}

variable "POSTGRES_DB" {
  description = "PostgreSQL database name (matches docker-compose POSTGRES_DB)"
  default     = "releasetrace"
}

variable "POSTGRES_PORT" {
  description = "Host port mapping for PostgreSQL (matches docker-compose POSTGRES_PORT)"
  default     = "5432"
}

variable "RABBITMQ_USER" {
  description = "RabbitMQ user (matches docker-compose RABBITMQ_USER)"
  default     = "releasetrace"
}

variable "RABBITMQ_PASSWORD" {
  description = "RabbitMQ password (matches docker-compose RABBITMQ_PASSWORD)"
  default     = "devpassword"
}

variable "RABBITMQ_PORT" {
  description = "Host port mapping for RabbitMQ AMQP (matches docker-compose RABBITMQ_PORT)"
  default     = "5672"
}

variable "RABBITMQ_MANAGEMENT_PORT" {
  description = "Host port mapping for RabbitMQ management UI (matches docker-compose RABBITMQ_MANAGEMENT_PORT)"
  default     = "15672"
}

variable "RUSTFS_ACCESS_KEY" {
  description = "RustFS access key (matches docker-compose RUSTFS_ACCESS_KEY)"
  default     = "releasetrace"
}

variable "RUSTFS_SECRET_KEY" {
  description = "RustFS secret key (matches docker-compose RUSTFS_SECRET_KEY)"
  default     = "devpassword"
}

variable "RUSTFS_API_PORT" {
  description = "Host port mapping for RustFS API (matches docker-compose RUSTFS_API_PORT)"
  default     = "9000"
}

variable "RUSTFS_CONSOLE_PORT" {
  description = "Host port mapping for RustFS console (matches docker-compose RUSTFS_CONSOLE_PORT)"
  default     = "9001"
}

variable "RUSTFS_ENDPOINT" {
  description = "RustFS endpoint URL (matches docker-compose RUSTFS_ENDPOINT)"
  default     = "http://localhost:9000"
}