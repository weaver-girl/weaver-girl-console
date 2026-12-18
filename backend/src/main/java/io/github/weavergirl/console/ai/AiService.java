package io.github.weavergirl.console.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.weavergirl.console.agent.Agent;
import io.github.weavergirl.console.agent.AgentClient;
import io.github.weavergirl.console.agent.AgentService;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Pulls each agent's AI judgements into the console's database.
 *
 * <p>The console does not judge anything itself: it stores what the agent's {@code /ai/decisions}
 * ring exposes, so an operator can see the verdicts across agents in one place. Duplicates are
 * skipped by the agent id, the decision time and the subject id, so re-pulling is harmless.
 */
@Service
public class AiService {

  private static final Logger log = LoggerFactory.getLogger(AiService.class);

  private final AiDecisionRepository decisions;
  private final AgentService agents;
  private final AgentClient client;
  private final ObjectMapper mapper;

  public AiService(
      AiDecisionRepository decisions, AgentService agents, AgentClient client, ObjectMapper mapper) {
    this.decisions = decisions;
    this.agents = agents;
    this.client = client;
    this.mapper = mapper;
  }

  public List<AiDecision> list(Long agentId) {
    return decisions.findByAgentIdOrderByDecidedAtDesc(agentId);
  }

  /**
   * Pulls one agent's decisions.
   *
   * @param agent the agent
   * @return how many new rows were stored
   */
  public int pull(Agent agent) {
    AgentClient.AgentReply reply = client.get(agent, "/ai/decisions");
    if (!reply.ok() || reply.body() == null) {
      log.debug("agent {} has no decisions endpoint: {}", agent.getName(), reply.error());
      return 0;
    }
    Map<String, Object> document;
    try {
      document = mapper.readValue(
          reply.body(), new TypeReference<Map<String, Object>>() {});
    } catch (Exception bad) {
      log.debug("agent {} returned a non-JSON decisions body", agent.getName());
      return 0;
    }
    Object list = document.get("decisions");
    if (!(list instanceof List)) {
      return 0;
    }
    int stored = 0;
    for (Object element : (List<?>) list) {
      if (!(element instanceof Map)) {
        continue;
      }
      Map<?, ?> record = (Map<?, ?>) element;
      // An undecided entry is the ring's "the floor scored below its thresholds" note, not a
      // judgement: it carries no verdict, confidence or engine, and storing it would only fill the
      // governance page with empty rows.
      if (Boolean.TRUE.equals(record.get("undecided"))) {
        continue;
      }
      long timestamp = asLong(record.get("timestamp"));
      String subjectId = asString(record.get("subjectId"));
      if (timestamp <= 0) {
        continue;
      }
      Instant decidedAt = Instant.ofEpochMilli(timestamp);
      if (decisions.existsByAgentIdAndDecidedAtAndSubjectId(agent.getId(), decidedAt, subjectId)) {
        continue;
      }
      decisions.save(
          new AiDecision(
              agent.getId(),
              decidedAt,
              asString(record.get("requester")),
              asString(record.get("pipeline")),
              subjectId,
              asString(record.get("category")),
              asString(record.get("verdict")),
              record.get("confidence") instanceof Number
                  ? ((Number) record.get("confidence")).doubleValue()
                  : null,
              Boolean.TRUE.equals(record.get("actionable")),
              asString(record.get("engine")),
              asString(record.get("rationale"))));
      stored++;
    }
    return stored;
  }

  /** Pulls every agent's decisions on a fixed delay. */
  @Scheduled(fixedDelayString = "${console.ai-pull-interval-ms:60000}")
  public void pullAll() {
    for (Agent agent : agents.list()) {
      try {
        pull(agent);
      } catch (RuntimeException failure) {
        log.warn("pulling decisions from {} failed: {}", agent.getName(), failure.toString());
      }
    }
  }

  private static String asString(Object value) {
    return value == null ? null : String.valueOf(value);
  }

  private static long asLong(Object value) {
    if (value instanceof Number) {
      return ((Number) value).longValue();
    }
    try {
      return Long.parseLong(String.valueOf(value));
    } catch (NumberFormatException notANumber) {
      return 0L;
    }
  }
}
