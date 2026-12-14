# Weaver-Girl Console

**English** · [简体中文](README.zh-CN.md)

A runtime control plane for the [Weaver-Girl](https://github.com/weaver-girl/weaver-girl) hook
base: which agents are running, what their management API reports, which AI judgements they
made and which hook rules were applied to them.

> **Console vs. registry.** [`weaver-girl-registry`](https://github.com/weaver-girl/weaver-girl-registry)
> manages the *plugin lifecycle* — versions, upload, verification, deployment sets — and does not
> read agent traffic. This console manages the *running agent*: it polls each instance's `apiPort`
> management API (the same endpoints a curl already reaches), stores snapshots for a trend, lets an
> operator apply a hook rule and pulls the AI decisions the agent exposes. They are complementary,
> not overlapping.

## What it does

| Area | Does |
| --- | --- |
| **Fleet** | Register an agent by its management URL; a scheduled sweep polls `/status` and stores a snapshot, and a fleet summary aggregates counts across all agents |
| **Instance** | Live counters (`interceptorCount`, `totalIntercepts`, AI state), a snapshot timeline, and a one-click refresh |
| **Hook rules** | Apply a `STANDARD` / `CATCH` / `FIELD` hook through the agent's `POST /ai/command`; the agent's own parser and reviewer decide. A refusal is shown with the agent's reason and nothing is recorded |
| **AI governance** | Pull the agent's `/ai/decisions` ring into MySQL (deduplicated), show verdict, engine, rationale and the requesting feature across agents |
| **Exposure** | API on one port; Swagger UI at `/swagger-ui.html` |

The console **never** reaches into an agent's JVM and never executes a model's answer. It sends the
same natural-language instruction a curl would, and the agent applies it through its own registry,
parser and (when enabled) governance reviewer.

## Stack

- **Backend** Spring Boot 3.5 · Spring Data JPA · Flyway · Springdoc · MySQL 8 · Redis
- **Frontend** TypeScript · React 19 · Ant Design 5 · Vite 6 · React Router 7

## Run it

```bash
# 1. build the frontend into the backend, then the jar
scripts/build.sh

# 2. point it at a MySQL/Redis (defaults match the registry's local compose on 13311/16381)
scripts/run-local.sh --daemon      # http://127.0.0.1:18130

# or the whole stack in Docker (copy deploy/.env.example to deploy/.env first)
docker compose -f deploy/docker-compose.yml up -d
```

Register an agent:

```bash
curl -X POST http://127.0.0.1:18130/api/agents \
  -H 'Content-Type: application/json' \
  -d '{"name":"orders-prod-01","baseUrl":"http://10.0.0.12:9402","environment":"prod"}'
```

The agent must have been started with `apiPort` set (the management API); `endpointAuthToken` is
optional and, when set, goes into the agent's `authToken` field.

## Endpoints

| Method | Path | Does |
| --- | --- | --- |
| GET | `/api/fleet` | Cross-agent summary |
| GET/POST | `/api/agents` | List / register |
| GET/PUT/DELETE | `/api/agents/{id}` | Detail / update / remove |
| POST | `/api/agents/{id}/refresh` | Poll now |
| GET | `/api/agents/{id}/history` | Snapshot timeline |
| GET/POST | `/api/agents/{id}/hooks` | List / apply a hook rule |
| POST | `/api/agents/{id}/hooks/{ruleId}/revoke` | Revoke |
| GET | `/api/agents/{id}/decisions` | Stored AI decisions |
| POST | `/api/agents/{id}/decisions/refresh` | Pull now |

## Scope of the first cut

- **Auth**: the API is unauthenticated and the compose file binds it to loopback. Put it behind a
  reverse proxy with TLS and SSO before exposing it beyond the host; a user model and RBAC are the
  next step, not in this cut.
- **Agent token** is stored in plaintext in MySQL; encrypt it at rest (a KMS or a column cipher)
  before production.
- Redundant fields are stored verbatim (`status_json`), so a new counter the agent adds shows up
  without a schema change.

## License

MIT.
