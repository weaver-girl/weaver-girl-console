package io.github.weavergirl.console.ai;

import io.github.weavergirl.console.agent.Agent;
import io.github.weavergirl.console.agent.AgentService;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The AI decisions the console pulled from an agent. */
@RestController
@RequestMapping("/api/agents/{agentId}/decisions")
public class AiController {

  private final AiService ai;
  private final AgentService agents;

  public AiController(AiService ai, AgentService agents) {
    this.ai = ai;
    this.agents = agents;
  }

  @GetMapping
  public List<AiDecision> list(@PathVariable Long agentId) {
    return ai.list(agentId);
  }

  /** Pulls the agent's current ring now, rather than waiting for the scheduled sweep. */
  @PostMapping("/refresh")
  public Map<String, Object> refresh(@PathVariable Long agentId) {
    Agent agent = agents.get(agentId);
    return Map.of("stored", ai.pull(agent));
  }
}
