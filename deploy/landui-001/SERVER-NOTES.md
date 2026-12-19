# landui-001 production notes (Weaver-Girl console)

What runs on the host and how it is deployed. The host is `landui-001`
(`ssh landui-001`, Ubuntu 24.04, 4 vCPU / 8G). Public entry:
`https://weaver.myaigchub.cn` (A record `weaver` -> 43.228.79.80 in Aliyun DNS).

## Architecture: two containers, one origin

| Piece | Where | Port | Fronted by |
| --- | --- | --- | --- |
| Frontend (SPA, nginx) | container `weaver-girl-console-frontend` | 127.0.0.1:18140 | host nginx `/` |
| Backend (Spring Boot) | container `weaver-girl-console-backend` | 127.0.0.1:18130 | frontend nginx `/api` |
| PostgreSQL 16 (host package) | host `postgresql`, db `weaver_console` | 127.0.0.1:5432 | user `console` |
| Redis (host package) | host `redis-server` | 127.0.0.1:6379 | password in the compose env file |
| Demo sample agent (optional) | systemd `weaver-girl-sample` | 18110 (app) / 19430 (management) | host nginx `/demo`, `/demo-admin` |
| Demo model stand-in (optional) | systemd `weaver-demo-llm` | 127.0.0.1:19500 | loopback only |

The frontend container's nginx serves the SPA and proxies `/api` to the backend container over
the compose network, so the browser sees one origin. The backend container keeps a loopback host
port only for the deploy health check.

Authentication is **GitHub OAuth** (`/api/auth/github/start|callback|status|me`): a one-time state
in Redis, verified-email or allow-list admission, and a stateless JWT in the SPA. There is no
Basic auth on the vhost any more; the host nginx only terminates TLS and forwards.

## Host files

```
/opt/weaver-girl-console/deploy/docker-compose.yml   installed by the Release workflow
/opt/weaver-girl-console/deploy/.env                 compose variables (0600, DB/OAuth/JWT)
/opt/weaver-girl-console/deploy/deploy.sh            pull, up, health check, rollback
/opt/weaver-girl-console/current-tag                 the tag that passed its health check
/etc/nginx/sites-available/weaver.myaigchub.cn.conf  vhost (nginx 12380/12443 behind sslh)
```

## CI/CD

`.github/workflows/ci.yml` tests the backend and builds the SPA on every push and PR.
`.github/workflows/release.yml` (on main) builds both images, pushes
`ghcr.io/weaver-girl/weaver-girl-console-backend:<sha>` and `...-frontend:<sha>` (plus `latest`
on main), then deploys. Old GHCR versions are pruned to the newest few after each release.

The deploy job runs on a self-hosted runner on this host (`landui-001` label), because a
GitHub-hosted runner has no route into the LAN. Install it once:

```bash
mkdir -p /opt/wgc-runner && cd /opt/wgc-runner
curl -fsSL -O https://github.com/actions/runner/releases/download/v2.329.0/actions-runner-linux-x64-2.329.0.tar.gz
tar xzf actions-runner-linux-x64-2.329.0.tar.gz
./config.sh --url https://github.com/weaver-girl/weaver-girl-console \
  --token <registration-token> --name landui-001 --labels landui-001 --unattended
./svc.sh install && ./svc.sh start
```

The runner user needs docker access (`usermod -aG docker <runner-user>`) and write access to
`/opt/weaver-girl-console`.

## GitHub OAuth app

Create an OAuth app (Settings -> Developer settings -> OAuth Apps) with

- Homepage URL: `https://weaver.myaigchub.cn`
- Authorization callback URL: `https://weaver.myaigchub.cn/api/auth/github/callback`

and put its Client ID / Secret into the `CONSOLE_GITHUB_CLIENT_ID` / `CONSOLE_GITHUB_CLIENT_SECRET`
repo secrets, together with `CONSOLE_JWT_SECRET` (32+ random bytes) and the database passwords.
`CONSOLE_GITHUB_ALLOWED_LOGINS` is a comma list of GitHub logins admitted; empty means any account
with a verified email.

## Redeploying by hand

```bash
cd /opt/weaver-girl-console/deploy
docker login ghcr.io                          # once per token lifetime
sudo GHCR_USER=CC11001100 ./deploy.sh <tag>   # pull, up, health-check, rollback
```

## Agent config rules that bit us (demo only)

- Only **one** top-level `plugins` key. A second `plugins:` block makes SnakeYAML report
  "duplicate keys found : plugins" and the block is dropped.
- Plugin options are **flat top-level scalars** namespaced as `plugins.<pluginName>.<key>`
  (e.g. `plugins.jetty.slowRequestThreshold`).
- `exception-monitor` requires an option (`classPattern`); with none it joins the inactive set.
