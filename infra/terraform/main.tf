# Terraform configuration matching release-trace local Docker Compose services
# Uses only 'null' provider (no cloud credentials needed)
# Resources are defined conceptually to match docker-compose.yml services

# PostgreSQL resource concept - matches docker-compose postgres service
resource "null_resource" "postgres" {
  provisioner "local-exec" {
    command = <<EOT
      echo "PostgreSQL service configuration:"
      echo "  User:     ${var.POSTGRES_USER}"
      echo "  Database: ${var.POSTGRES_DB}"
      echo "  Port:     ${var.POSTGRES_PORT}"
      echo "  Password: [REDACTED]"
      echo "  Health check: pg_isready -U ${var.POSTGRES_USER} -d ${var.POSTGRES_DB}"
    EOT
  }

  # No connection attempted - just documents the configuration
}

# RabbitMQ resource concept - matches docker-compose rabbitmq service
resource "null_resource" "rabbitmq" {
  provisioner "local-exec" {
    command = <<EOT
      echo "RabbitMQ service configuration:"
      echo "  User:     ${var.RABBITMQ_USER}"
      echo "  Port:     ${var.RABBITMQ_PORT}"
      echo "  Management UI: http://localhost:${var.RABBITMQ_MANAGEMENT_PORT}"
      echo "  Health check: rabbitmq-diagnostics -q ping"
    EOT
  }
}

# RustFS resource concept - matches docker-compose rustfs service
resource "null_resource" "rustfs" {
  provisioner "local-exec" {
    command = <<EOT
      echo "RustFS service configuration:"
      echo "  Access Key: ${var.RUSTFS_ACCESS_KEY}"
      echo "  API Port:   ${var.RUSTFS_API_PORT}"
      echo "  Console Port: ${var.RUSTFS_CONSOLE_PORT}"
      echo "  Endpoint:   ${var.RUSTFS_ENDPOINT}"
      echo "  Health check: curl -fsS http://127.0.0.1:${var.RUSTFS_API_PORT}/health/ready"
    EOT
  }
}

# Data volumes concept - matches docker-compose volumes
resource "null_resource" "postgres_data" {
  provisioner "local-exec" {
    command = <<EOT
      echo "PostgreSQL data volume: postgres-data"
      echo "  Persists PostgreSQL data directory: /var/lib/postgresql/data"
    EOT
  }
}

resource "null_resource" "rustfs_data" {
  provisioner "local-exec" {
    command = <<EOT
      echo "RustFS data volume: rustfs-data"
      echo "  Persists RustFS data directory: /data"
    EOT
  }
}