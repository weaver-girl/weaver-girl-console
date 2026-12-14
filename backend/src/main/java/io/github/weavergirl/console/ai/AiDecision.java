package io.github.weavergirl.console.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** One judgement read from an agent's {@code /ai/decisions}. */
@Entity
@Table(name = "ai_decision")
public class AiDecision {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "agent_id", nullable = false)
  private Long agentId;

  @Column(name = "decided_at", nullable = false)
  private Instant decidedAt;

  @Column(length = 128)
  private String requester;

  @Column(length = 128)
  private String pipeline;

  @Column(name = "subject_id", length = 512)
  private String subjectId;

  @Column(length = 128)
  private String category;

  @Column(length = 32)
  private String verdict;

  private Double confidence;

  @Column(nullable = false)
  private boolean actionable;

  @Column(length = 128)
  private String engine;

  @Column(length = 1024)
  private String rationale;

  protected AiDecision() {}

  public AiDecision(
      Long agentId,
      Instant decidedAt,
      String requester,
      String pipeline,
      String subjectId,
      String category,
      String verdict,
      Double confidence,
      boolean actionable,
      String engine,
      String rationale) {
    this.agentId = agentId;
    this.decidedAt = decidedAt;
    this.requester = requester;
    this.pipeline = pipeline;
    this.subjectId = subjectId;
    this.category = category;
    this.verdict = verdict;
    this.confidence = confidence;
    this.actionable = actionable;
    this.engine = engine;
    this.rationale = rationale;
  }

  public Long getId() {
    return id;
  }

  public Long getAgentId() {
    return agentId;
  }

  public Instant getDecidedAt() {
    return decidedAt;
  }

  public String getRequester() {
    return requester;
  }

  public String getPipeline() {
    return pipeline;
  }

  public String getSubjectId() {
    return subjectId;
  }

  public String getCategory() {
    return category;
  }

  public String getVerdict() {
    return verdict;
  }

  public Double getConfidence() {
    return confidence;
  }

  public boolean isActionable() {
    return actionable;
  }

  public String getEngine() {
    return engine;
  }

  public String getRationale() {
    return rationale;
  }
}
