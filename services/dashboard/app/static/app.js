/* Release-Trace console — status polling and rendering. */
(() => {
  "use strict";

  const STATUS_URL = "/api/status";
  const POLL_INTERVAL_MS = 10_000;

  const STATUS_LABELS = {
    healthy: "Healthy",
    configured: "Configured",
    unreachable: "Unreachable",
  };

  const pill = document.getElementById("health-pill");
  const pillLabel = document.getElementById("health-pill-label");
  const serviceList = document.getElementById("service-list");
  const checkedAt = document.getElementById("checked-at");

  function setPill(state, label) {
    pill.dataset.state = state;
    pillLabel.textContent = label;
  }

  function formatTime(value) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? "—" : date.toLocaleTimeString();
  }

  function serviceRow(service) {
    const row = document.createElement("li");
    row.className = "service";

    const identity = document.createElement("div");
    identity.className = "service__identity";

    const name = document.createElement("span");
    name.className = "service__name";
    name.textContent = service.name;

    const detail = document.createElement("span");
    detail.className = "service__detail";
    detail.textContent = service.detail || "";

    identity.append(name, detail);

    const chip = document.createElement("span");
    chip.className = "status";
    chip.dataset.status = service.status;
    chip.textContent = STATUS_LABELS[service.status] || service.status;

    row.append(identity, chip);
    return row;
  }

  function renderStatus(payload) {
    const services = Array.isArray(payload.services) ? payload.services : [];
    serviceList.replaceChildren(...services.map(serviceRow));

    const summary = payload.summary || {};
    if (summary.state === "nominal") {
      setPill("nominal", "All systems nominal");
    } else {
      const count = summary.unreachable || 0;
      setPill("degraded", `${count} service${count === 1 ? "" : "s"} unreachable`);
    }

    checkedAt.textContent = formatTime(payload.checked_at);
  }

  function renderOffline() {
    setPill("offline", "Status API unreachable");
    checkedAt.textContent = "—";

    if (serviceList.children.length === 0) {
      serviceList.append(serviceRow({ name: "status-api", status: "unreachable", detail: STATUS_URL }));
    }
  }

  async function refresh() {
    try {
      const response = await fetch(STATUS_URL, {
        cache: "no-store",
        headers: { Accept: "application/json" },
      });
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      renderStatus(await response.json());
    } catch (error) {
      renderOffline();
    }
  }

  refresh();
  window.setInterval(refresh, POLL_INTERVAL_MS);
})();
