#!/usr/bin/env bash
# Delete all but the newest few GHCR tags, so storage stays small. Docker is already logged in
# to ghcr.io (the deploy job logs in); this script reads its credential and talks the registry API.
#   prune-ghcr.sh <owner> <keep>
# The package is private: the pull-only token a deploy needs cannot delete versions, so the
# workflow passes a token with the `delete:packages` scope through GHCR_TOKEN.
set -euo pipefail
OWNER="${1:?owner}"
KEEP="${2:-3}"
OWNER="$(echo "$OWNER" | tr '[:upper:]' '[:lower:]')"
TOKEN="${GHCR_TOKEN:?GHCR_TOKEN (delete:packages) is required}"
USER="${GHCR_USER:-weaver-girl}"

api() { curl -fsSL -u "$USER:$TOKEN" "$@"; }

for name in weaver-girl-console-backend weaver-girl-console-frontend; do
  tags=$(api "https://ghcr.io/v2/$OWNER/$name/tags/list" \
    | python3 -c "import sys,json; print('\n'.join(json.load(sys.stdin).get('tags') or []))") || tags=""
  tags=$(printf '%s\n' "$tags" | grep -v '^latest$' | grep -E '^[0-9a-f]{7}$' | sort -r)
  keep_list=$(printf '%s\n' "$tags" | head -n "$KEEP")
  for tag in $tags; do
    echo "$keep_list" | grep -qx "$tag" && continue
    digest=$(api -I "https://ghcr.io/v2/$OWNER/$name/manifests/$tag" \
      -H "Accept: application/vnd.oci.image.index.v1+json,application/vnd.docker.distribution.manifest.v2+json" \
      | awk 'tolower($1)=="docker-content-digest:" {print $2}' | tr -d '\r')
    if [ -n "$digest" ]; then
      api -X DELETE "https://ghcr.io/v2/$OWNER/$name/manifests/$digest" > /dev/null || true
      echo "$name: deleted $tag"
    fi
  done
done
