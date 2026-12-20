#!/usr/bin/env bash
# Bring up (or refresh) the console's two containers by hand on landui-001.
#   up.sh <backend-jar> <frontend-dist.tgz>       # both are local paths on the host
#
# The backend runs on the host network so it reaches PostgreSQL and Redis on 127.0.0.1; the
# frontend nginx also runs on the host network and forwards /api to 127.0.0.1:18130.
set -euo pipefail
ROOT=/opt/weaver-girl-console

if [ "$#" -ge 1 ] && [ -n "$1" ]; then install -m 644 "$1" "$ROOT/app/console.jar"; fi
if [ "$#" -ge 2 ] && [ -n "$2" ]; then
  mkdir -p "$ROOT/spa.new" && tar xzf "$2" -C "$ROOT/spa.new"
  rm -rf "$ROOT/spa" && mv "$ROOT/spa.new" "$ROOT/spa"
fi

docker rm -f weaver-girl-console-backend > /dev/null 2>&1 || true
CONSOLE_TAG="${CONSOLE_TAG:-manual-$(date +%Y%m%d%H%M)}" "$ROOT/deploy/run-backend-env.sh" > /dev/null

docker rm -f weaver-girl-console-frontend > /dev/null 2>&1 || true
docker run -d --name weaver-girl-console-frontend --restart unless-stopped --network host \
  -e BACKEND_UPSTREAM=127.0.0.1:18130 -e FRONTEND_PORT=18140 -e FRONTEND_BIND=127.0.0.1 \
  weaver-girl-console-frontend:local > /dev/null

for i in $(seq 1 40); do
  curl -fsS -m 3 http://127.0.0.1:18130/actuator/health 2>/dev/null | grep -q '"UP"' && { echo "backend up"; break; }
  sleep 3
done
curl -sS -m 5 -o /dev/null -w "frontend %{http_code}\n" http://127.0.0.1:18140/
curl -sS -m 5 -o /dev/null -w "api-gate %{http_code}\n" http://127.0.0.1:18140/api/agents
