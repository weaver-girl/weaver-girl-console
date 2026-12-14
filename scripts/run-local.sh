#!/usr/bin/env bash
# Run the console as a plain java process against MySQL/Redis already on the host.
#   scripts/run-local.sh            # foreground
#   scripts/run-local.sh --daemon   # background, log at /tmp/wgc/app.log
set -euo pipefail
cd "$(dirname "$0")/.."

JAR=backend/target/weaver-girl-console.jar
[ -f "$JAR" ] || { echo "missing $JAR — run: scripts/build.sh" >&2; exit 1; }

export CONSOLE_PORT="${CONSOLE_PORT:-18130}"
export CONSOLE_DB_URL="${CONSOLE_DB_URL:-jdbc:mysql://127.0.0.1:13311/weaver_console?useUnicode=true&characterEncoding=utf8&serverTimezone=UTC&allowPublicKeyRetrieval=true&useSSL=false}"
export CONSOLE_DB_USER="${CONSOLE_DB_USER:-registry}"
export CONSOLE_DB_PASSWORD="${CONSOLE_DB_PASSWORD:-registry-change-me}"
export CONSOLE_REDIS_HOST="${CONSOLE_REDIS_HOST:-127.0.0.1}"
export CONSOLE_REDIS_PORT="${CONSOLE_REDIS_PORT:-16381}"

if [ "${1:-}" = "--daemon" ]; then
  mkdir -p /tmp/wgc
  nohup java -jar "$JAR" > /tmp/wgc/app.log 2>&1 &
  echo "started pid $! — log: /tmp/wgc/app.log — http://127.0.0.1:$CONSOLE_PORT/"
else
  exec java -jar "$JAR"
fi
