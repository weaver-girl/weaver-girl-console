#!/usr/bin/env bash
# Build both halves: the frontend, then the backend with the built frontend baked in.
#   scripts/build.sh          # build only
set -euo pipefail
cd "$(dirname "$0")/.."

(cd frontend && npm install --no-audit --no-fund && npx tsc -b && npx vite build)
rm -rf backend/src/main/resources/static
mkdir -p backend/src/main/resources/static
cp -r frontend/dist/* backend/src/main/resources/static/
(cd backend && ./mvnw -q -DskipTests package)
echo "built: backend/target/weaver-girl-console.jar"
