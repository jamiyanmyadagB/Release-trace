"""Release-Trace webhook receiver.

Day 1 scope: health probe and a placeholder GitHub ingress route.

Day 2 replaces the placeholder with signature verification, payload
normalisation and a RabbitMQ publish — both changes stay inside this service.
"""

from fastapi import FastAPI

SERVICE_NAME = "webhook-receiver"

app = FastAPI(title="Release-Trace · webhook-receiver", version="0.1.0")


@app.get("/health")
async def health() -> dict[str, str]:
    """Liveness probe used by Docker Compose, CI and the dashboard."""
    return {"status": "ok", "service": SERVICE_NAME}


@app.post("/webhook/github", status_code=501)
async def github_webhook() -> dict[str, str]:
    """Ingress placeholder; wired to RabbitMQ on Day 2."""
    return {"detail": "Webhook ingestion implemented on Day 2"}
