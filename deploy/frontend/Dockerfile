# The frontend image: the Vite build served by nginx, which also forwards /api to the backend
# container. Built from the repository root:
#   docker build -f deploy/frontend/Dockerfile -t weaver-girl-console-frontend .
FROM node:22-alpine AS build
WORKDIR /build
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM nginx:1.27-alpine
COPY deploy/frontend/nginx.conf /etc/nginx/templates/default.conf.template
# Defaults for a compose network; deploy/landui-001/SERVER-NOTES.md shows the host-network run.
ENV BACKEND_UPSTREAM=backend:18130 \
    FRONTEND_PORT=80 \
    FRONTEND_BIND=0.0.0.0
COPY --from=build /build/dist /usr/share/nginx/html
EXPOSE 80
