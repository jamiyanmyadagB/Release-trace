"""Release-Trace dashboard.

Day 1 scope: health probe, a live service-status API and the static release
console. `GET /api/status` probes the webhook receiver over HTTP and reports the
compose-declared broker, database and worker as `configured` until Days 2-3 add
real connectivity checks (the response shape stays the same, only values change).
"""

from __future__ import annotations

import os
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import httpx
from fastapi import FastAPI
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles

SERVICE_NAME = "dashboard"
STATIC_DIR = Path(__file__).parent / "static"

WEBHOOK_RECEIVER_URL = os.getenv("WEBHOOK_RECEIVER_URL", "http://webhook-receiver:8000").rstrip("/")
PROBE_TIMEOUT_SECONDS = float(os.getenv("PROBE_TIMEOUT_SECONDS", "2.5"))

RABBITMQ_HOST = os.getenv("RABBITMQ_HOST", "rabbitmq")
RABBITMQ_PORT = os.getenv("RABBITMQ_PORT", "5672")
POSTGRES_HOST = os.getenv("POSTGRES_HOST", "postgres")
POSTGRES_PORT = os.getenv("POSTGRES_PORT", "5432")
POSTGRES_DB = os.getenv("POSTGRES_DB", "releasetrace")

app = FastAPI(title="Release-Trace · dashboard", version="0.1.0")
app.mount("/static", StaticFiles(directory=STATIC_DIR), name="static")


@app.get("/health")
async def health() -> dict[str, str]:
    """Liveness probe used by Docker Compose and CI."""
    return {"status": "ok", "service": SERVICE_NAME}


@app.get("/", include_in_schema=False)
async def index() -> FileResponse:
    """Serve the release console."""
    return FileResponse(STATIC_DIR / "index.html", media_type="text/html")


async def _probe_health(url: str) -> tuple[str, str]:
    """Return `(status, detail)` for an HTTP health endpoint."""
    try:
        async with httpx.AsyncClient(timeout=PROBE_TIMEOUT_SECONDS) as client:
            response = await client.get(url)
    except httpx.HTTPError as exc:
        return "unreachable", f"{url} · {type(exc).__name__}"

    if response.status_code == 200:
        return "healthy", f"{url} · HTTP 200"
    return "unreachable", f"{url} · HTTP {response.status_code}"


@app.get("/api/status")
async def status() -> dict[str, Any]:
    """Live service status backing the console health bar."""
    receiver_status, receiver_detail = await _probe_health(f"{WEBHOOK_RECEIVER_URL}/health")

    services = [
        {
            "name": "webhook-receiver",
            "status": receiver_status,
            "detail": receiver_detail,
        },
        {
            "name": "dashboard",
            "status": "healthy",
            "detail": "GET /health · static console served locally",
        },
        {
            "name": "rabbitmq",
            "status": "configured",
            "detail": f"amqp://{RABBITMQ_HOST}:{RABBITMQ_PORT} · consumer binds on Day 3",
        },
        {
            "name": "postgres",
            "status": "configured",
            "detail": f"postgres://{POSTGRES_HOST}:{POSTGRES_PORT}/{POSTGRES_DB} · schema lands on Day 3",
        },
        {
            "name": "worker",
            "status": "configured",
            "detail": "SIGTERM-ready process · no consumer registered yet",
        },
    ]

    counts = Counter(service["status"] for service in services)
    checked_at = datetime.now(timezone.utc).isoformat(timespec="seconds").replace("+00:00", "Z")

    return {
        "checked_at": checked_at,
        "services": services,
        "summary": {
            "state": "nominal" if counts["unreachable"] == 0 else "degraded",
            "healthy": counts["healthy"],
            "configured": counts["configured"],
            "unreachable": counts["unreachable"],
        },
    }
