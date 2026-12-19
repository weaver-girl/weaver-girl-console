#!/usr/bin/env bash
# Build both halves independently: the SPA the frontend container serves, and the backend jar
# the backend container runs. They are separate images now; nothing is baked into the jar.
#   scripts/build.sh          # build only
set -euo pipefail
cd "$(dirname "$0")/.."

(cd frontend && npm ci --no-audit --no-fund && npx tsc -b && npx vite build)
(cd backend && ./mvnw -q -B -DskipTests package)
echo "built: frontend/dist (frontend image) and backend/target/weaver-girl-console.jar (backend image)"
