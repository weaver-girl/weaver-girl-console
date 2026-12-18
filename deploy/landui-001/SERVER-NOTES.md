# landui-001 production notes (Weaver-Girl console)

What runs on the host and how to redeploy it. The host is `landui-001`
(`ssh landui-001`, Ubuntu 24.04, 4 vCPU / 8G). Public entry:
`https://weaver.myaigchub.cn` (A record `weaver` -> 43.228.79.80 in Aliyun DNS).

## Topology

| Piece | Where | Port | Fronted by |
| --- | --- | --- | --- |
| Console (Spring Boot, jar) | `weaver-girl-console.service` | 127.0.0.1:18130 | nginx 12443 `/` |
| Sample app + agent (Jetty + javaagent) | `weaver-girl-sample.service` | 18110 (app) / 19430 (management API) | nginx `/demo/` and `/demo-admin/` |
| Stand-in OpenAI-compatible model | `weaver-demo-llm.service` | 127.0.0.1:19500 | loopback only |
| MySQL | host `mysqld`, db `weaver_console` | 127.0.0.1:3306 | user `console` (GRANT on that db only) |
| Redis | host `redis-server` | 127.0.0.1:6379 | `CONSOLE_REDIS_PASSWORD` in `bin/env.sh` (0600) |

nginx: `/etc/nginx/sites-available/weaver.myaigchub.cn.conf` (symlinked into
`sites-enabled`), listening on 12380/12443 behind the host's SSLH multiplexer on :80/:443
(the `*.myaigchub.cn` wildcard cert is in `/etc/nginx/ssl/`). The whole vhost is behind
HTTP Basic: the console has no authentication of its own yet, and its API can apply hooks
to registered agents. The credential file is `/etc/nginx/weaver.htpasswd` (root:www-data,
0640) and is not in the repository.

## Layout on the host

```
/opt/weaver-girl-console/app/console.jar     the fat jar (frontend baked in)
/opt/weaver-girl-console/bin/env.sh          env for the service (0600)
/opt/weaver-girl-console/bin/start.sh        ExecStart
/opt/weaver-girl-console/logs/app.log        stdout/stderr
/opt/weaver-girl-agent/                       agent jar, sample classes+jar, lib/*.jar, plugins/*1.1.0.jar
/opt/weaver-girl-sample/agent.yml             the agent's YAML config (shape below matters)
/opt/weaver-girl-sample/bin/start.sh          javaagent + sample launcher
/opt/weaver-girl-sample/demo-llm.py           stand-in model (only reachable on 127.0.0.1)
/opt/weaver-girl-sample/logs/app.log
```

## Agent config rules that bit us

- Only **one** top-level `plugins` key. A second `plugins:` block (e.g. a bare `servlet:` map)
  makes SnakeYAML report "duplicate keys found : plugins" and the block is dropped.
- Plugin options are **flat top-level scalars** namespaced as
  `plugins.<pluginName>.<key>` (e.g. `plugins.jetty.slowRequestThreshold`). A YAML map under
  `servlet:` does not reach the plugin.
- `exception-monitor` requires an option (`classPattern`); with none it joins the inactive set.
- Triage subscribes to the event bus; useful event types in this sample are `slow-jetty`
  (Jetty plugin, threshold `plugins.jetty.slowRequestThreshold`), `slow-query` (JDBC),
  `exception` (exception-monitor, active when `classPattern` is set) and `request-error`
  (servlet plugin). The sample's own `UserServlet` goes through `HttpServlet.service`, not the
  servlet plugin's `slow-request` path, so `slow-jetty` is the request-level signal that fires
  here.

## Redeploying

Releases are built on the workstation and copied, not built by CI: the frontend build and
`mvn package` are cheap locally, and the Actions minute budget is not spent on a demo.

```bash
# 1. workstation
scripts/build.sh                                   # frontend -> backend/static -> fat jar
scp backend/target/weaver-girl-console.jar landui-001:/opt/weaver-girl-console/app/console.jar
# 2. host
systemctl restart weaver-girl-console
curl -s http://127.0.0.1:18130/actuator/health    # {"status":"UP"}
```

Agent/sample changes (only after a `weaver-girl` build):

```bash
scp weaver-girl-agent/target/weaver-girl-agent-1.1.0.jar landui-001:/opt/weaver-girl-agent/
scp -r weaver-girl-agent/target/plugins/*-1.1.0.jar landui-001:/opt/weaver-girl-agent/plugins/
systemctl restart weaver-girl-sample
```

## Demo surface

`https://weaver.myaigchub.cn/` console · `/demo/health` · `/demo/users?name=X` ·
`/demo/users?slow=true` (6s; produces a `slow-jetty` incident, which triage scores) ·
`/demo-admin/status` · `/demo-admin/ai/decisions`.

Note: `totalIntercepts` on the agent's `/status` only counts calls that reached an
**already-weaving** class (`InterceptorHolder`), so freshly registered hooks do not raise it on
classes that were transformed earlier; the per-hook registrations show in `/lifecycle` instead.
