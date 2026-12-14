package io.github.weavergirl.console.hook;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.weavergirl.console.agent.Agent;
import io.github.weavergirl.console.agent.AgentClient;
import io.github.weavergirl.console.agent.AgentService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Applies and revokes hook rules through an agent's {@code POST /ai/command} endpoint.
 *
 * <p>The console does not invent a hook language: it sends the instruction the agent's model
 * prompt expects, the agent validates the pointcut with its own parser, and the reviewer (when the
 * governance plugin is on) refuses a proposal it would not accept. A refusal is reported to the
 * operator with the agent's reason, and the rule row is left unrecorded.
 */
@Service
public class HookService {

  private final HookRuleRepository rules;
  private final AgentService agents;
  private final AgentClient client;
  private final ObjectMapper mapper;

  public HookService(
      HookRuleRepository rules, AgentService agents, AgentClient client, ObjectMapper mapper) {
    this.rules = rules;
    this.agents = agents;
    this.client = client;
    this.mapper = mapper;
  }

  public List<HookRule> list(Long agentId) {
    return rules.findByAgentIdOrderByAppliedAtDesc(agentId);
  }

  /**
   * Applies a hook rule on an agent.
   *
   * @param agentId the target agent
   * @param name the rule name
   * @param pointcut the pointcut, or null for a field hook
   * @param className the class selector for a field hook, or null
   * @param fieldName the field selector for a field hook, or null
   * @param adviceMode {@code STANDARD}, {@code FIELD} or {@code CATCH}
   * @param operator who is applying it
   * @return the applied rule
   * @throws IllegalStateException when the agent refuses the proposal or cannot be reached
   */
  public HookRule apply(
      Long agentId,
      String name,
      String pointcut,
      String className,
      String fieldName,
      String adviceMode,
      String operator) {
    Agent agent = agents.get(agentId);
    String instruction = instructionFor(name, pointcut, className, fieldName, adviceMode);
    AgentClient.AgentReply reply =
        client.post(agent, "/ai/command", bodyOf(instruction));
    if (!reply.ok()) {
      throw new IllegalStateException(
          "the agent refused the hook: " + (reply.body() == null ? reply.error() : reply.body()));
    }
    if (reply.body() != null && reply.body().contains("\"success\":false")) {
      throw new IllegalStateException("the agent did not apply the hook: " + reply.body());
    }
    HookRule rule = new HookRule(agentId, name, pointcut, adviceMode, null, operator);
    return rules.save(rule);
  }

  /**
   * Revokes a rule by unregistering it on the agent, then marking the row revoked.
   *
   * @param ruleId the rule
   * @return the row, with {@code revokedAt} set
   */
  public HookRule revoke(Long ruleId) {
    HookRule rule =
        rules.findById(ruleId).orElseThrow(() -> new IllegalArgumentException("no rule " + ruleId));
    Agent agent = agents.get(rule.getAgentId());
    String instruction = "remove hook " + rule.getName();
    client.post(agent, "/ai/command", bodyOf(instruction));
    rule.revoke();
    return rules.save(rule);
  }

  /** The natural-language instruction the agent's prompt turns back into the fixed vocabulary. */
  private static String instructionFor(
      String name, String pointcut, String className, String fieldName, String adviceMode) {
    StringBuilder instruction = new StringBuilder();
    instruction.append("register a hook named ").append(name);
    if ("FIELD".equalsIgnoreCase(adviceMode)) {
      instruction.append(" on field ").append(fieldName).append(" of class ").append(className);
    } else if ("CATCH".equalsIgnoreCase(adviceMode)) {
      instruction.append(" catching exceptions on ").append(pointcut);
    } else {
      instruction.append(" on ").append(pointcut);
    }
    return instruction.toString();
  }

  private String bodyOf(String instruction) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("instruction", instruction);
    return io.github.weavergirl.console.common.Json.write(body);
  }
}
