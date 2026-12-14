# 架构

```
浏览器 (React + Ant Design)
   │  /api/*
   ▼
Spring Boot 控制台 ── 定时轮询 ──► 各 agent 管理 API (/status, /ai/decisions, /ai/command)
   │
   ├─ MySQL: agent, agent_snapshot, hook_rule, ai_decision (Flyway 管理)
   └─ Redis: 预留（跨实例的操作节流）
```

## 关键设计

- **轮询而非推送。** agent 管理 API 是拉取式的（HTTP GET），控制台按固定间隔扫描并落快照。
  一条时间线由此自然产生，不需要 agent 侧新增任何东西。
- **冗余存储。** `agent_snapshot.status_json` 原样保存 `/status` 的响应，agent 新增的计数字段
  无需改表即可显示；只有需要在 SQL 里过滤的字段（如 AI 判定）才建列。
- **幂等采集。** AI 判定按 `(agent_id, decided_at, subject_id)` 去重，重复拉取无副作用。
- **失败即值。** 不可达的实例返回一个 `unreachable` 值而不是抛异常，实例群页面里一个掉线的实例
  不影响其余实例的展示。

## 表

| 表 | 用途 |
| --- | --- |
| `agent` | 实例注册（名称、管理地址、环境、可选令牌） |
| `agent_snapshot` | 每次 `/status` 轮询的响应与可达性，按时间保留 |
| `hook_rule` | 经控制台下发的 Hook 规则及其下发人/撤回状态 |
| `ai_decision` | 从 `/ai/decisions` 拉取的判定，去重后跨实例检索 |
