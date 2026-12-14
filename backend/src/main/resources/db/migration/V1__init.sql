-- An agent instance the console can reach and has been registered against.
CREATE TABLE agent (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(128) NOT NULL,
    base_url VARCHAR(512) NOT NULL,
    environment VARCHAR(64) NOT NULL DEFAULT 'default',
    auth_token VARCHAR(512) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_name_env (name, environment)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- One poll of an agent's /status. Kept so a fleet page can show a trend, not only the latest value.
CREATE TABLE agent_snapshot (
    id BIGINT NOT NULL AUTO_INCREMENT,
    agent_id BIGINT NOT NULL,
    status_json JSON NOT NULL,
    ai_json JSON NULL,
    reachable TINYINT(1) NOT NULL,
    error VARCHAR(512) NULL,
    fetched_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_snapshot_agent_time (agent_id, fetched_at),
    CONSTRAINT fk_snapshot_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- A hook rule an operator applied through the console: the pointcut, the mode and who applied it.
CREATE TABLE hook_rule (
    id BIGINT NOT NULL AUTO_INCREMENT,
    agent_id BIGINT NOT NULL,
    name VARCHAR(128) NOT NULL,
    pointcut VARCHAR(1024) NULL,
    advice_mode VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    note VARCHAR(512) NULL,
    applied_by VARCHAR(128) NOT NULL,
    applied_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NULL,
    PRIMARY KEY (id),
    KEY idx_hook_agent (agent_id),
    CONSTRAINT fk_hook_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- A judgement the console read from an agent's /ai/decisions endpoint.
CREATE TABLE ai_decision (
    id BIGINT NOT NULL AUTO_INCREMENT,
    agent_id BIGINT NOT NULL,
    decided_at DATETIME(3) NOT NULL,
    requester VARCHAR(128) NULL,
    pipeline VARCHAR(128) NULL,
    subject_id VARCHAR(512) NULL,
    category VARCHAR(128) NULL,
    verdict VARCHAR(32) NULL,
    confidence DOUBLE NULL,
    actionable TINYINT(1) NOT NULL DEFAULT 0,
    engine VARCHAR(128) NULL,
    rationale VARCHAR(1024) NULL,
    PRIMARY KEY (id),
    KEY idx_decision_agent_time (agent_id, decided_at),
    CONSTRAINT fk_decision_agent FOREIGN KEY (agent_id) REFERENCES agent (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
