"""Release-Trace worker entrypoint.

Day 1 scope: start, log readiness and stop cleanly on SIGTERM/SIGINT. The
RabbitMQ consumer attaches in Day 3 by handing a consumer loop the `stop`
event from `main()` — no changes to packaging, Dockerfile or Compose needed.
"""

from __future__ import annotations

import logging
import signal
import threading

SERVICE_NAME = "worker"

logger = logging.getLogger(SERVICE_NAME)


def _configure_logging() -> None:
    logging.basicConfig(
        level=logging.INFO,
        format="%(asctime)s level=%(levelname)s service=%(name)s %(message)s",
    )


def main() -> int:
    """Block until a shutdown signal arrives, then exit cleanly."""
    _configure_logging()

    stop = threading.Event()

    def _request_shutdown(signum: int, _frame: object) -> None:
        logger.info("shutdown requested signal=%s", signal.Signals(signum).name)
        stop.set()

    signal.signal(signal.SIGTERM, _request_shutdown)
    signal.signal(signal.SIGINT, _request_shutdown)

    logger.info("worker ready: no consumer registered yet (RabbitMQ consumer lands on Day 3)")

    stop.wait()

    logger.info("worker stopped cleanly")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
