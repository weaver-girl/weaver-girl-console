#!/usr/bin/env bash
# Set the GitHub OAuth app credentials on landui-001 and restart the backend.
#
#   set-github-oauth.sh <client-id> <client-secret> [allowed-logins]
#
# The values go into /opt/weaver-girl-console/deploy/.env (0600) and the backend container is
# restarted; the secret is never echoed. allowed-logins is a comma list of GitHub logins; when
# omitted the current value is kept.
set -euo pipefail
CLIENT_ID="${1:?usage: set-github-oauth.sh <client-id> <client-secret> [allowed-logins]}"
CLIENT_SECRET="${2:?client secret is required}"
ALLOWED="${3:-}"
ROOT=/opt/weaver-girl-console
ENV_FILE="$ROOT/deploy/.env"

case "$CLIENT_ID" in
  Ov23*|Iv23*) : ;;
  *) echo "warning: '$CLIENT_ID' does not look like a GitHub OAuth client id (Ov23li...)" >&2 ;;
esac

[ -f "$ENV_FILE" ] || { echo "missing $ENV_FILE" >&2; exit 1; }
cp "$ENV_FILE" "$ENV_FILE.bak-$(date +%Y%m%d%H%M)"

set_value() {
  local key="$1" value="$2"
  if grep -q "^$key=" "$ENV_FILE"; then
    python3 - "$ENV_FILE" "$key" "$value" <<'PY'
import sys
path, key, value = sys.argv[1], sys.argv[2], sys.argv[3]
lines = open(path).read().splitlines()
out = []
for line in lines:
    if line.startswith(key + '='):
        out.append(key + '=' + value)
    else:
        out.append(line)
open(path, 'w').write('\n'.join(out) + '\n')
PY
  else
    printf '%s=%s\n' "$key" "$value" >> "$ENV_FILE"
  fi
}

set_value CONSOLE_GITHUB_CLIENT_ID "$CLIENT_ID"
set_value CONSOLE_GITHUB_CLIENT_SECRET "$CLIENT_SECRET"
if [ -n "$ALLOWED" ]; then
  set_value CONSOLE_GITHUB_ALLOWED_LOGINS "$ALLOWED"
fi
chmod 600 "$ENV_FILE"

"$ROOT/deploy/up.sh" > /dev/null
for i in $(seq 1 40); do
  body=$(curl -fsS -m 3 http://127.0.0.1:18130/api/auth/github/status 2>/dev/null || true)
  case "$body" in
    *'"configured":true'*)
      echo "GitHub sign-in is configured: $body"
      exit 0
      ;;
  esac
  sleep 3
done

echo "GitHub sign-in did not report configured; recent backend log:" >&2
docker logs --tail 80 weaver-girl-console-backend >&2 || true
exit 1
