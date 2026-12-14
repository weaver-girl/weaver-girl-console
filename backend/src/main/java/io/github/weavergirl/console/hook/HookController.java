package io.github.weavergirl.console.hook;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Hook rules applied through the console. */
@RestController
@RequestMapping("/api/agents/{agentId}/hooks")
public class HookController {

  private final HookService hooks;

  public HookController(HookService hooks) {
    this.hooks = hooks;
  }

  @GetMapping
  public List<HookRule> list(@PathVariable Long agentId) {
    return hooks.list(agentId);
  }

  @PostMapping
  public HookRule apply(@PathVariable Long agentId, @RequestBody Map<String, Object> body) {
    String name = text(body, "name");
    String pointcut = text(body, "pointcut");
    String className = text(body, "className");
    String fieldName = text(body, "fieldName");
    String adviceMode = text(body, "adviceMode");
    String operator = text(body, "operator");
    if (operator == null || operator.isBlank()) {
      operator = "console";
    }
    Map<String, Object> request = body;
    return hooks.apply(agentId, name, pointcut, className, fieldName, adviceMode, operator);
  }

  @PostMapping("/{ruleId}/revoke")
  public HookRule revoke(@PathVariable Long agentId, @PathVariable Long ruleId) {
    return hooks.revoke(ruleId);
  }

  private static String text(Map<String, Object> body, String key) {
    Object value = body.get(key);
    return value == null ? null : String.valueOf(value);
  }
}
