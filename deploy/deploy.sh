# Deploy the two console images on landui-001 and wait for them to come up.
#
# Run on the host by the Release workflow (deploy/deploy.sh <tag>), or by hand:
#   sudo -E ./deploy.sh <tag>
#
# Files it expects on the host, written by the workflow:
#   /opt/weaver-girl-console/deploy/.env          compose variables (0600)
#   /opt/weaver-girl-console/ghcr-token           token for `docker login ghcr.io` (0600)
#   /opt/weaver-girl-console/deploy/docker-compose.yml
set -euo pipefail

TAG="${1:?usage: deploy.sh <image-tag>}"
ROOT=/opt/weaver-girl-console
COMPOSE=(docker compose -p weaver-girl-console -f "$ROOT/deploy/docker-compose.yml")

cd "$ROOT/deploy"
# The packages are public; when they are not, a token at $ROOT/ghcr-token makes the pull work.
if [ -s "$ROOT/ghcr-token" ]; then
  docker login ghcr.io -u "${GHCR_USER:-weaver-girl}" --password-stdin < "$ROOT/ghcr-token"
fi

# Remember the tag that is running now, so a failed health check can go back to it.
if [ -f "$ROOT/current-tag" ]; then
  cp "$ROOT/current-tag" "$ROOT/previous-tag"
fi

# Containers left by a manual run have the same names; compose cannot adopt them.
docker rm -f weaver-girl-console-backend weaver-girl-console-frontend > /dev/null 2>&1 || true

CONSOLE_TAG="$TAG" "${COMPOSE[@]}" pull
CONSOLE_TAG="$TAG" "${COMPOSE[@]}" up -d --remove-orphans

for i in $(seq 1 40); do
  if curl -fsS http://127.0.0.1:18130/actuator/health | grep -q '"UP"'; then
    echo "$TAG" > "$ROOT/current-tag"
    echo "backend healthy after ~$((i * 3))s"
    exit 0
  fi
  sleep 3
done

echo "backend did not become healthy; recent logs:" >&2
"${COMPOSE[@]}" logs --tail 120 backend >&2 || true
if [ -f "$ROOT/previous-tag" ]; then
  PREVIOUS="$(cat "$ROOT/previous-tag")"
  echo "rolling back to $PREVIOUS" >&2
  CONSOLE_TAG="$PREVIOUS" "${COMPOSE[@]}" up -d --remove-orphans || true
fi
exit 1
