package io.github.weavergirl.console.agent;

import jakarta.persistence.Column;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One poll of an agent's {@code /status}. */
@Entity
@Table(name = "agent_snapshot")
public class AgentSnapshot {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "agent_id", nullable = false)
  private Long agentId;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "status_json", nullable = false)
  private String statusJson;

  @JdbcTypeCode(SqlTypes.JSON)
  @Column(name = "ai_json")
  private String aiJson;

  @Column(nullable = false)
  private boolean reachable;

  @Column(length = 512)
  private String error;

  @Column(name = "fetched_at", nullable = false)
  private Instant fetchedAt = Instant.now();

  protected AgentSnapshot() {}

  public AgentSnapshot(
      Long agentId, String statusJson, String aiJson, boolean reachable, String error) {
    this.agentId = agentId;
    this.statusJson = statusJson;
    this.aiJson = aiJson;
    this.reachable = reachable;
    this.error = error;
  }

  public Long getId() {
    return id;
  }

  public Long getAgentId() {
    return agentId;
  }

  public String getStatusJson() {
    return statusJson;
  }

  public String getAiJson() {
    return aiJson;
  }

  public boolean isReachable() {
    return reachable;
  }

  public String getError() {
    return error;
  }

  public Instant getFetchedAt() {
    return fetchedAt;
  }
}
