package io.github.weavergirl.console.hook;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** A hook rule an operator applied through the console. */
@Entity
@Table(name = "hook_rule")
public class HookRule {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "agent_id", nullable = false)
  private Long agentId;

  @Column(nullable = false, length = 128)
  private String name;

  @Column(length = 1024)
  private String pointcut;

  @Column(name = "advice_mode", nullable = false, length = 32)
  private String adviceMode = "STANDARD";

  @Column(length = 512)
  private String note;

  @Column(name = "applied_by", nullable = false, length = 128)
  private String appliedBy;

  @Column(name = "applied_at", nullable = false)
  private Instant appliedAt = Instant.now();

  @Column(name = "revoked_at")
  private Instant revokedAt;

  protected HookRule() {}

  public HookRule(
      Long agentId, String name, String pointcut, String adviceMode, String note, String appliedBy) {
    this.agentId = agentId;
    this.name = name;
    this.pointcut = pointcut;
    this.adviceMode = adviceMode == null || adviceMode.isBlank() ? "STANDARD" : adviceMode;
    this.note = note;
    this.appliedBy = appliedBy;
  }

  public Long getId() {
    return id;
  }

  public Long getAgentId() {
    return agentId;
  }

  public String getName() {
    return name;
  }

  public String getPointcut() {
    return pointcut;
  }

  public String getAdviceMode() {
    return adviceMode;
  }

  public String getNote() {
    return note;
  }

  public String getAppliedBy() {
    return appliedBy;
  }

  public Instant getAppliedAt() {
    return appliedAt;
  }

  public Instant getRevokedAt() {
    return revokedAt;
  }

  public void revoke() {
    this.revokedAt = Instant.now();
  }
}
