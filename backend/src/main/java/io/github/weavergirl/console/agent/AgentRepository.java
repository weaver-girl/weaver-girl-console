package io.github.weavergirl.console.agent;

import org.springframework.data.jpa.repository.JpaRepository;

/** Persistence for registered agents. */
public interface AgentRepository extends JpaRepository<Agent, Long> {}
