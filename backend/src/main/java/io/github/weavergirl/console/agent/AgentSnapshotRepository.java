package io.github.weavergirl.console.agent;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Persistence for snapshots. */
public interface AgentSnapshotRepository extends JpaRepository<AgentSnapshot, Long> {

  Optional<AgentSnapshot> findTopByAgentIdOrderByFetchedAtDesc(Long agentId);

  List<AgentSnapshot> findByAgentIdOrderByFetchedAtDesc(Long agentId);

  @Modifying
  @Query("delete from AgentSnapshot s where s.fetchedAt < ?1")
  int deleteOlderThan(Instant cutoff);
}
