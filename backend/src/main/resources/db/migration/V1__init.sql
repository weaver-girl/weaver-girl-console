-- PostgreSQL schema for the console. Flyway creates the tables; Hibernate only validates them.

-- An agent instance the console can reach and has been registered against.
CREATE TABLE agent (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    base_url VARCHAR(512) NOT NULL,
    environment VARCHAR(64) NOT NULL DEFAULT 'default',
    auth_token VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_agent_name_env UNIQUE (name, environment)
);

-- One poll of an agent's /status. Kept so a fleet page can show a trend, not only the latest value.
CREATE TABLE agent_snapshot (
    id BIGSERIAL PRIMARY KEY,
    agent_id BIGINT NOT NULL,
    status_json JSONB NOT NULL,
    ai_json JSONB,
    reachable BOOLEAN NOT NULL,
    error VARCHAR(512),
    fetched_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_snapshot_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
);
CREATE INDEX idx_snapshot_agent_time ON agent_snapshot (agent_id, fetched_at);

-- A hook rule an operator applied through the console: the pointcut, the mode and who applied it.
CREATE TABLE hook_rule (
    id BIGSERIAL PRIMARY KEY,
    agent_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    pointcut VARCHAR(1024),
    advice_mode VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    note VARCHAR(512),
    applied_by VARCHAR(128) NOT NULL,
    applied_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    CONSTRAINT fk_hook_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
);
CREATE INDEX idx_hook_agent ON hook_rule (agent_id);

-- A judgement the console read from an agent's /ai/decisions endpoint.
CREATE TABLE ai_decision (
    id BIGSERIAL PRIMARY KEY,
    agent_id BIGINT NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL,
    requester VARCHAR(128),
    pipeline VARCHAR(128),
    subject_id VARCHAR(512),
    category VARCHAR(128),
    verdict VARCHAR(32),
    confidence DOUBLE PRECISION,
    actionable BOOLEAN NOT NULL DEFAULT FALSE,
    engine VARCHAR(128),
    rationale VARCHAR(1024),
    CONSTRAINT fk_decision_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
);
CREATE INDEX idx_decision_agent_time ON ai_decision (agent_id, decided_at);

-- A member who signed in with GitHub. There is no password: identity is proved by the OAuth flow.
CREATE TABLE console_user (
    id BIGSERIAL PRIMARY KEY,
    github_id VARCHAR(64) NOT NULL,
    login VARCHAR(64) NOT NULL,
    name VARCHAR(128),
    email VARCHAR(255),
    avatar_url VARCHAR(512),
    created_at TIMESTAMPTZ NOT NULL,
    last_login_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_console_user_github UNIQUE (github_id)
);
