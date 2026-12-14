package io.github.weavergirl.console.hook;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for console-applied hook rules. */
public interface HookRuleRepository extends JpaRepository<HookRule, Long> {

  List<HookRule> findByAgentIdOrderByAppliedAtDesc(Long agentId);
}
