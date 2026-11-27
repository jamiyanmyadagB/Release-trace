#!/usr/bin/env sh
set -eu
failed=0
check() {
  label="$1"; ok="$2"; detail="$3"
  if [ "$ok" = true ]; then printf '[OK] %s — %s\n' "$label" "$detail"; else printf '[MISSING] %s — %s\n' "$label" "$detail"; failed=1; fi
}
java_line=$(java --version 2>&1 | head -n 1 || true)
java_major=$(printf '%s' "$java_line" | sed -E 's/.*version "?([0-9]+).*/\1/')
[ "$java_major" = 21 ] && java_ok=true || java_ok=false
check 'Java 21' "$java_ok" "$java_line"
node_line=$(node --version 2>&1 || true)
node_major=$(printf '%s' "$node_line" | sed -E 's/^v?([0-9]+).*/\1/')
[ "${node_major:-0}" -ge 20 ] && node_ok=true || node_ok=false
check 'Node.js 20+' "$node_ok" "$node_line"
command -v npm >/dev/null 2>&1 && npm_ok=true || npm_ok=false
check 'npm' "$npm_ok" 'Install Node.js with npm'
docker info --format '{{.ServerVersion}}' >/dev/null 2>&1 && docker_ok=true || docker_ok=false
check 'Docker Engine' "$docker_ok" 'Start Docker Desktop'
[ -f .env ] && env_ok=true || env_ok=false
check '.env file' "$env_ok" 'Copy .env.example to .env'
for port in 8080 5173 5432 5672 9000 9001 15672; do
  if command -v powershell.exe >/dev/null 2>&1; then
    powershell.exe -NoProfile -Command "(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue) -eq \$null" >/dev/null 2>&1 && port_ok=true || port_ok=false
  else
    port_ok=true
  fi
  check "Port $port" "$port_ok" 'available or check the process using it'
done
[ "$failed" -eq 0 ] || exit 1
