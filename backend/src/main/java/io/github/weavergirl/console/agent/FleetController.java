package io.github.weavergirl.console.agent;

import io.github.weavergirl.console.ai.AiDecision;
import io.github.weavergirl.console.ai.AiService;
import io.github.weavergirl.console.common.Json;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** A cross-agent summary: what the fleet looks like right now. */
@RestController
@RequestMapping("/api/fleet")
public class FleetController {

  private final AgentService agents;
  private final AiService ai;

  public FleetController(AgentService agents, AiService ai) {
    this.agents = agents;
    this.ai = ai;
  }

  /**
   * The fleet summary.
   *
   * <p>Counts, not payloads: how many agents are registered and reachable, how many AI decisions
   * are stored and how many of them were actionable, and how many of the errors the latest
   * snapshots reported.
   */
  @GetMapping
  public Map<String, Object> summary() {
    List<Agent> fleet = agents.list();
    Map<Long, AgentSnapshot> latest = agents.latestByAgent();
    int reachable = 0;
    long intercepts = 0;
    long aiAvailable = 0;
    List<Map<String, Object>> rows = new ArrayList<>();
    for (Agent agent : fleet) {
      AgentSnapshot snapshot = latest.get(agent.getId());
      boolean up = snapshot != null && snapshot.isReachable();
      if (up) {
        reachable++;
      }
      Map<String, Object> status = null;
      if (snapshot != null && snapshot.isReachable()) {
        try {
          status = Json.parseObject(snapshot.getStatusJson());
        } catch (RuntimeException notJson) {
          status = null;
        }
      }
      if (status != null) {
        intercepts += number(status.get("totalIntercepts"));
        Object aiState = status.get("ai");
        if (aiState instanceof Map && Boolean.TRUE.equals(((Map<?, ?>) aiState).get("available"))) {
          aiAvailable++;
        }
      }
      Map<String, Object> row = new LinkedHashMap<>();
      row.put("id", agent.getId());
      row.put("name", agent.getName());
      row.put("environment", agent.getEnvironment());
      row.put("reachable", up);
      row.put("interceptorCount", status == null ? null : status.get("interceptorCount"));
      row.put("totalIntercepts", status == null ? null : status.get("totalIntercepts"));
      row.put("ai", status == null ? null : status.get("ai"));
      row.put("lastSeen", snapshot == null ? null : snapshot.getFetchedAt());
      rows.add(row);
    }

    List<AiDecision> decisions = new ArrayList<>();
    for (Agent agent : fleet) {
      decisions.addAll(ai.list(agent.getId()));
    }
    int actionable = 0;
    for (AiDecision decision : decisions) {
      if (decision.isActionable()) {
        actionable++;
      }
    }

    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("agents", fleet.size());
    summary.put("reachable", reachable);
    summary.put("unreachable", fleet.size() - reachable);
    summary.put("intercepts", intercepts);
    summary.put("aiAvailable", aiAvailable);
    summary.put("decisions", decisions.size());
    summary.put("actionableDecisions", actionable);
    summary.put("generatedAt", Instant.now());
    summary.put("rows", rows);
    return summary;
  }

  private static long number(Object value) {
    return value instanceof Number ? ((Number) value).longValue() : 0L;
  }
}
