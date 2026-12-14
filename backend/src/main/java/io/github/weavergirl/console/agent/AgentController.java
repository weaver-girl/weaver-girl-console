package io.github.weavergirl.console.agent;

import io.github.weavergirl.console.common.ApiException;
import io.github.weavergirl.console.common.Json;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The agent fleet and its snapshots. */
@RestController
@RequestMapping("/api/agents")
public class AgentController {

  private final AgentService agents;

  public AgentController(AgentService agents) {
    this.agents = agents;
  }

  @GetMapping
  public List<Map<String, Object>> list() {
    Map<Long, AgentSnapshot> latest = agents.latestByAgent();
    List<Map<String, Object>> result = new ArrayList<>();
    for (Agent agent : agents.list()) {
      result.add(describe(agent, latest.get(agent.getId())));
    }
    return result;
  }

  @GetMapping("/{id}")
  public Map<String, Object> get(@PathVariable Long id) {
    Agent agent = agents.get(id);
    Map<String, Object> body = describe(agent, agents.latest(id));
    AgentSnapshot latest = agents.latest(id);
    if (latest != null) {
      body.put("status", Json.parseObject(latest.getStatusJson()));
      body.put("error", latest.getError());
      body.put("fetchedAt", latest.getFetchedAt());
    }
    return body;
  }

  @PostMapping
  public Map<String, Object> create(@RequestBody Map<String, Object> body) {
    String name = require(body, "name");
    String baseUrl = require(body, "baseUrl");
    Agent agent =
        agents.create(name, baseUrl, text(body, "environment"), text(body, "authToken"));
    return describe(agent, agents.latest(agent.getId()));
  }

  @PutMapping("/{id}")
  public Map<String, Object> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
    Agent agent =
        agents.update(
            id,
            require(body, "name"),
            require(body, "baseUrl"),
            text(body, "environment"),
            text(body, "authToken"));
    return describe(agent, agents.latest(id));
  }

  @DeleteMapping("/{id}")
  public Map<String, Object> delete(@PathVariable Long id) {
    agents.delete(id);
    return Map.of("deleted", id);
  }

  /** Polls one agent now, rather than waiting for the scheduled sweep. */
  @PostMapping("/{id}/refresh")
  public Map<String, Object> refresh(@PathVariable Long id) {
    Agent agent = agents.get(id);
    return describe(agent, agents.poll(agent));
  }

  /** The snapshot history, newest first. */
  @GetMapping("/{id}/history")
  public List<AgentSnapshot> history(
      @PathVariable Long id, @RequestParam(defaultValue = "50") int limit) {
    if (!agents.list().stream().anyMatch(a -> a.getId().equals(id))) {
      throw new ApiException(404, "no agent " + id);
    }
    return agents.history(id, Math.max(1, Math.min(limit, 500)));
  }

  private static Map<String, Object> describe(Agent agent, AgentSnapshot latest) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("id", agent.getId());
    body.put("name", agent.getName());
    body.put("baseUrl", agent.getBaseUrl());
    body.put("environment", agent.getEnvironment());
    body.put("createdAt", agent.getCreatedAt());
    body.put("updatedAt", agent.getUpdatedAt());
    body.put("reachable", latest != null && latest.isReachable());
    if (latest != null) {
      Map<String, Object> status = null;
      try {
        status = Json.parseObject(latest.getStatusJson());
      } catch (RuntimeException notJson) {
        status = null;
      }
      if (status != null) {
        body.put("interceptorCount", status.get("interceptorCount"));
        body.put("totalIntercepts", status.get("totalIntercepts"));
        body.put("ai", status.get("ai"));
      }
    }
    return body;
  }

  private static String require(Map<String, Object> body, String key) {
    String value = text(body, key);
    if (value == null || value.isBlank()) {
      throw new ApiException(400, "missing '" + key + "'");
    }
    return value;
  }

  private static String text(Map<String, Object> body, String key) {
    Object value = body.get(key);
    return value == null ? null : String.valueOf(value);
  }
}
