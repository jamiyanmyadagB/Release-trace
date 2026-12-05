# Release-Trace

Release-Trace is a software release tracking platform. It collects verifiable evidence about software releases and presents it to technical and non-technical stakeholders.

## Tech Stack

- **Backend**: Java 21 / Spring Boot
- **Frontend**: React 18 / Vite / TypeScript
- **Infrastructure**: PostgreSQL, RabbitMQ, RustFS (S3-compatible)
- **CI/CD**: GitHub Actions

## Getting Started

### Prerequisites

- Java 21
- Node.js 20+
- Maven 3.9+
- Docker Desktop

### Clone & Run

```bash
git clone https://github.com/jamiyanmyadagB/Release-trace.git
cd Release-trace
cp .env.example .env
docker compose up -d
```

### Backend

```bash
cd backend
mvn spring-boot:run
```

### Frontend

```bash
cd frontend
npm install
npm run dev
```

### Access

- Frontend: http://localhost:5173
- Backend API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

## License

MIT