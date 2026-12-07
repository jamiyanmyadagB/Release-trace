# values-dev.tfvars - Safe local development placeholder values
# These match the docker-compose.yml defaults and are NOT real credentials

POSTGRES_USER     = "releasetrace"
POSTGRES_PASSWORD = "devpassword"
POSTGRES_DB       = "releasetrace"
POSTGRES_PORT     = "5432"

RABBITMQ_USER            = "releasetrace"
RABBITMQ_PASSWORD        = "devpassword"
RABBITMQ_PORT            = "5672"
RABBITMQ_MANAGEMENT_PORT = "15672"

RUSTFS_ACCESS_KEY   = "releasetrace"
RUSTFS_SECRET_KEY   = "devpassword"
RUSTFS_API_PORT     = "9000"
RUSTFS_CONSOLE_PORT = "9001"
RUSTFS_ENDPOINT     = "http://localhost:9000"