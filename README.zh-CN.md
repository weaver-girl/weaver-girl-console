# Weaver-Girl 控制台

**简体中文** · [English](README.md)

[Weaver-Girl](https://github.com/weaver-girl/weaver-girl) 切面底座的**运行时控制面**：哪些实例在跑、
它们的管理 API 报了什么、做了哪些 AI 判定、给它们下发了哪些 Hook 规则。

> **控制台 ≠ 注册中心。** [`weaver-girl-registry`](https://github.com/weaver-girl/weaver-girl-registry)
> 管的是**插件生命周期**（版本、上传、校验、部署清单），不读 agent 流量。本控制台管的是**运行中的
> agent**：轮询每个实例 `apiPort` 的管理 API（和 curl 能打到的同一批端点），存快照看趋势，
> 让运维下发 Hook 规则，拉取 agent 暴露的 AI 判定。两者互补，不重复。

## 能力

| 领域 | 做什么 |
| --- | --- |
| **实例群** | 按管理地址注册实例；定时扫描 `/status` 存快照，总览页汇总全量计数 |
| **实例** | 实时计数（拦截器数、累计拦截、AI 状态）、快照时间线、一键刷新 |
| **Hook 规则** | 经 agent 的 `POST /ai/command` 下发 `STANDARD`/`CATCH`/`FIELD` 规则；由 agent 自己的切点解析与审查规则裁决，被拒时原样展示拒绝原因且不落库 |
| **AI 治理** | 把 agent 的 `/ai/decisions` 环形拉进 PostgreSQL（去重），跨实例查看结论、引擎、理由与请求来源 |
| **对外** | 单端口同时服务 API 与界面；`/swagger-ui.html` 提供接口文档 |

控制台**从不**进入 agent 的 JVM、也**从不执行**模型给出的答案：它发的就是 curl 也会发的那句自然
语言指令，由 agent 用自己的注册表、解析器与（启用时的）治理审查来落地。

>> **登录**：控制台用 GitHub OAuth 登录（无密码）。申请 Client ID / Secret 的完整步骤见
>> [`docs/03-github-oauth.zh-CN.md`](docs/03-github-oauth.zh-CN.md)。

## 技术栈

- **后端** Spring Boot 3.5 · Spring Security · Spring Data JPA · Flyway · Springdoc · PostgreSQL 16 · Redis
- **前端** TypeScript · React 19 · Ant Design 5 · Vite 6 · React Router 7

## 运行

```bash
# 1. 构建前端并打进后端，再打包 jar
scripts/build.sh

# 2. 指向一个 PostgreSQL/Redis（主机上的 5432/6379，或整栈 compose）
scripts/run-local.sh --daemon      # http://127.0.0.1:18130

# 或整栈 Docker（先把 deploy/.env.example 复制成 deploy/.env）
docker compose -f deploy/docker-compose.yml up -d
```

注册一个实例：

```bash
curl -X POST http://127.0.0.1:18130/api/agents \
  -H 'Content-Type: application/json' \
  -d '{"name":"orders-prod-01","baseUrl":"http://10.0.0.12:9402","environment":"prod"}'
```

该实例需以 `apiPort` 启动（管理 API）；`endpointAuthToken` 可选，设置时填进实例的 `authToken` 字段。

## 接口

| 方法 | 路径 | 作用 |
| --- | --- | --- |
| GET | `/api/fleet` | 跨实例汇总 |
| GET/POST | `/api/agents` | 列表 / 注册 |
| GET/PUT/DELETE | `/api/agents/{id}` | 详情 / 更新 / 删除 |
| POST | `/api/agents/{id}/refresh` | 立即轮询 |
| GET | `/api/agents/{id}/history` | 快照时间线 |
| GET/POST | `/api/agents/{id}/hooks` | 列出 / 下发 Hook 规则 |
| POST | `/api/agents/{id}/hooks/{ruleId}/revoke` | 撤回 |
| GET | `/api/agents/{id}/decisions` | 已存 AI 判定 |
| POST | `/api/agents/{id}/decisions/refresh` | 立即拉取 |

## 首版边界

- **鉴权**：API 要求 GitHub OAuth 会话（无会话返回 401），compose 只绑 loopback，公网入口在 nginx 之后加 TLS。
  只读/维护者等 RBAC 是下一步，不在本版。
- **实例令牌**在 PostgreSQL 明文存储；上生产前应做静态加密（KMS 或列加密）。
- 冗余字段原样存进 `status_json`，agent 新增计数字段无需改表即可显示。

## 许可

MIT。
