#!/usr/bin/env bash
# Register the local sample agent (the one scripts/smoke-agent.sh starts) with the console.
set -euo pipefail
CONSOLE="${CONSOLE:-http://127.0.0.1:18130}"
curl -sS -X POST "$CONSOLE/api/agents" -H 'Content-Type: application/json' \
  -d '{"name":"local-sample","baseUrl":"http://127.0.0.1:19430","environment":"local"}'
echo
