# Local infrastructure

The root `docker-compose.yml` is the single source of truth for local dependencies. It starts only PostgreSQL 16, RabbitMQ 3.13 (including its management UI), and RustFS; the backend, worker, and frontend run directly from VS Code.

From the repository root, copy `.env.example` to `.env` and run `docker compose up -d`. Use `docker compose ps` to inspect health. PostgreSQL is available at `localhost:5432`, RabbitMQ at `localhost:5672` and its management UI at `http://localhost:15672`, and RustFS at `http://localhost:9000` with its console at `http://localhost:9001`.

`infrastructure/docker-compose.yml` includes the root definition for tools that expect a Compose file under `infrastructure/`. Do not edit both files; edit the root definition only.
