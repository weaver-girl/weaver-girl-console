# landui-001 production notes (Weaver-Girl console)

What runs on the host and how it is deployed. The host is `landui-001`
(`ssh landui-001`, Ubuntu 24.04, 4 vCPU / 8G). Public entry:
`https://weaver.myaigchub.cn` (A record `weaver` -> 43.228.79.80 in Aliyun DNS).

## Architecture: two containers, one origin

| Piece | Where | Port | Fronted by |
| --- | --- | --- | --- |
| Frontend (SPA, nginx) | container `weaver-girl-console-frontend` | 127.0.0.1:18140 (host network) | host nginx `/` |
| Backend (Spring Boot) | container `weaver-girl-console-backend` | 127.0.0.1:18130 (host network) | frontend nginx `/api` |
| PostgreSQL 16 (host package) | host `postgresql`, db `weaver_console` | 127.0.0.1:5432 | user `console` |
| Redis (host package) | host `redis-server` | 127.0.0.1:6379 | password in the compose env file |
| Demo sample agent (optional) | systemd `weaver-girl-sample` | 18110 (app) / 19430 (management) | host nginx `/demo`, `/demo-admin` |
| Demo model stand-in (optional) | systemd `weaver-demo-llm` | 127.0.0.1:19500 | loopback only |

Both containers run with `network_mode: host` and bind loopback only (the backend through
`CONSOLE_BIND_ADDRESS`, the frontend through `FRONTEND_BIND`): a bridge network cannot reach the
host's PostgreSQL/Redis on `127.0.0.1`, and binding loopback keeps the console off the LAN.
The frontend's nginx serves the SPA and proxies `/api` to `127.0.0.1:18130`.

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

## How the containers actually run on this host (current state)

The host has no working path to GHCR (no public pull: the packages are private and the org
settings cannot be changed from here; GitHub also cannot reach the host's SSH). Until a
self-hosted runner exists, the stack is brought up by hand from the workstation:

```bash
# workstation
scripts/build.sh
scp backend/target/weaver-girl-console.jar landui-001:/tmp/console.jar
tar czf /tmp/spa.tgz -C frontend/dist . && scp /tmp/spa.tgz landui-001:/tmp/
scp deploy/frontend/nginx.conf landui-001:/tmp/nginx.conf   # only after a config change
# host
install -m 644 /tmp/nginx.conf /opt/weaver-girl-console/deploy/frontend-nginx.conf
/opt/weaver-girl-console/deploy/up.sh /tmp/console.jar /tmp/spa.tgz
```

`up.sh` puts the jar in `/opt/weaver-girl-console/app/console.jar` and the SPA in
`/opt/weaver-girl-console/spa/`, then starts both containers on the host network
(`weaver-girl-console-backend`, `weaver-girl-console-frontend:local`). The frontend image is
built on the workstation and copied with `docker save | gzip | scp | docker load`; the backend
runs the `eclipse-temurin:21-jre` image already on the host with the jar bind-mounted.

The public entry is `https://weaver.myaigchub.cn/`; `/api/**` answers 401 without a session
(GitHub sign-in is the gate), and `/demo`, `/demo-admin` are the sample agent's demo surface.

## GitHub-hosted-runner limits (why CI cannot deploy here)

A GitHub-hosted runner has no route to the LAN and the host has no route back to it
(`192.168.1.83` is only reachable from the LAN side). The deploy job therefore needs a runner
installed on this host. Installing one requires downloading the runner archive from
github.com/actions/runner/releases — this host reaches it at ~20KB/s and every fetch is cut
short, so the archive never completes. Once the runner is installed (`/opt/wgc-runner`, label
`landui-001`), the deploy job in `.github/workflows/release.yml` pulls the GHCR images and runs
`deploy.sh`; GHCR itself then needs a pull token or public packages, see the previous note.

## Sign-in debugging notes (2026-12-20)

- nginx `weaver.access.log` records the callback by code+state but **not** the redirect the
  backend actually answered; the backend log is the source of truth for refusals.
- A sign-in that reaches `GithubIdentityService: @login -> member #N` means GitHub was fine;
  if the SPA then lands on `/login` with 401s on `/api/auth/github/me`, the fault is the
  session filter/principal, not OAuth.
