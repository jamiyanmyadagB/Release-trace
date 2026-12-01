# Outputs matching docker-compose.yml service ports and connection info

output "postgres_connection" {
  description = "PostgreSQL connection information (matches docker-compose)"
  value = {
    host      = "localhost"
    port      = var.POSTGRES_PORT
    user      = var.POSTGRES_USER
    database  = var.POSTGRES_DB
    # Password is stored in .env, not exposed in outputs
  }
}

output "rabbitmq_connection" {
  description = "RabbitMQ connection information (matches docker-compose)"
  value = {
    host       = "localhost"
    amqp_port  = var.RABBITMQ_PORT
    management = "http://localhost:${var.RABBITMQ_MANAGEMENT_PORT}"
    user       = var.RABBITMQ_USER
  }
}

output "rustfs_connection" {
  description = "RustFS connection information (matches docker-compose)"
  value = {
    api_endpoint = var.RUSTFS_ENDPOINT
    api_port     = var.RUSTFS_API_PORT
    console_url   = "http://localhost:${var.RUSTFS_CONSOLE_PORT}"
    access_key   = var.RUSTFS_ACCESS_KEY
  }
}

output "docker_compose_service_map" {
  description = "Mapping of Docker Compose service names to Terraform resource names"
  value = {
    postgres    = "null_resource.postgres"
    rabbitmq    = "null_resource.rabbitmq"
    rustfs      = "null_resource.rustfs"
    postgres_vol = "null_resource.postgres_data"
    rustfs_vol  = "null_resource.rustfs_data"
  }
}