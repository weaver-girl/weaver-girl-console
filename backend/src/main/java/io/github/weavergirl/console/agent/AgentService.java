package io.github.weavergirl.console.agent;

import io.github.weavergirl.console.common.Json;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registers agents and keeps their snapshots current. */
@Service
public class AgentService {

  private static final Logger log = LoggerFactory.getLogger(AgentService.class);

  private final AgentRepository agents;
  private final AgentSnapshotRepository snapshots;
  private final AgentClient client;

  public AgentService(
      AgentRepository agents, AgentSnapshotRepository snapshots, AgentClient client) {
    this.agents = agents;
    this.snapshots = snapshots;
    this.client = client;
  }

  public List<Agent> list() {
    return agents.findAll();
  }

  public Agent get(Long id) {
    return agents.findById(id).orElseThrow(() -> new IllegalArgumentException("no agent " + id));
  }

  public Agent create(String name, String baseUrl, String environment, String authToken) {
    Agent agent = new Agent(name, baseUrl, environment, authToken);
    Agent saved = agents.save(agent);
    // Fetch one snapshot immediately, so a freshly registered agent is not blank on the fleet page.
    poll(saved);
    return saved;
  }

  public Agent update(Long id, String name, String baseUrl, String environment, String authToken) {
    Agent agent = get(id);
    agent.rename(name, baseUrl, environment, authToken);
    return agents.save(agent);
  }

  public void delete(Long id) {
    agents.deleteById(id);
  }

  /**
   * Polls one agent's {@code /status} and stores the result, reachable or not.
   *
   * @param agent the agent
   * @return the stored snapshot
   */
  public AgentSnapshot poll(Agent agent) {
    AgentClient.AgentReply reply = client.get(agent, "/status");
    String statusJson = "{}";
    String aiJson = null;
    boolean reachable = reply.ok();
    String error = reply.error();
    if (reachable) {
      statusJson = reply.body() == null ? "{}" : reply.body();
      try {
        Map<String, Object> parsed = Json.parseObject(statusJson);
        Object ai = parsed.get("ai");
        if (ai instanceof Map) {
          aiJson = Json.write(ai);
        }
      } catch (RuntimeException bad) {
        // A malformed body is stored as-is; the detail endpoint renders it verbatim.
        log.debug("agent {} returned a non-JSON status", agent.getName());
      }
    } else if (error == null) {
      error = "HTTP " + reply.status();
    }
    AgentSnapshot snapshot = new AgentSnapshot(agent.getId(), statusJson, aiJson, reachable, error);
    return snapshots.save(snapshot);
  }

  /** The latest snapshot of an agent, or null when it was never polled. */
  public AgentSnapshot latest(Long agentId) {
    return snapshots.findTopByAgentIdOrderByFetchedAtDesc(agentId).orElse(null);
  }

  /** The latest snapshot of every agent, keyed by agent id. */
  public Map<Long, AgentSnapshot> latestByAgent() {
    Map<Long, AgentSnapshot> result = new LinkedHashMap<>();
    for (Agent agent : agents.findAll()) {
      AgentSnapshot snapshot = latest(agent.getId());
      if (snapshot != null) {
        result.put(agent.getId(), snapshot);
      }
    }
    return result;
  }

  /** A trimmed history of one agent's snapshots, newest first. */
  public List<AgentSnapshot> history(Long agentId, int limit) {
    List<AgentSnapshot> all = snapshots.findByAgentIdOrderByFetchedAtDesc(agentId);
    return all.size() <= limit ? all : new ArrayList<>(all.subList(0, limit));
  }

  /** Polls every registered agent. Runs on a fixed delay so a fleet page stays current. */
  @Scheduled(fixedDelayString = "${console.poll-interval-ms:30000}")
  public void pollAll() {
    for (Agent agent : agents.findAll()) {
      try {
        poll(agent);
      } catch (RuntimeException failure) {
        log.warn("polling agent {} failed: {}", agent.getName(), failure.toString());
      }
    }
  }

  /** Drops snapshots older than the configured retention. */
  @Transactional
  public int prune(Instant cutoff) {
    return snapshots.deleteOlderThan(cutoff);
  }

  /** How long a snapshot is kept. */
  public Duration retentionDays(int days) {
    return Duration.ofDays(Math.max(1, days));
  }
}
