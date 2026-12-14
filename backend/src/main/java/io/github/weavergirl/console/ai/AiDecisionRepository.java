package io.github.weavergirl.console.ai;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for decisions pulled from agents. */
public interface AiDecisionRepository extends JpaRepository<AiDecision, Long> {

  List<AiDecision> findByAgentIdOrderByDecidedAtDesc(Long agentId);

  boolean existsByAgentIdAndDecidedAtAndSubjectId(
      Long agentId, Instant decidedAt, String subjectId);
}
