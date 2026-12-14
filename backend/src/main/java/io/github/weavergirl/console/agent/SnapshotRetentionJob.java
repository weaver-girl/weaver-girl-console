package io.github.weavergirl.console.agent;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Drops old snapshots, so the history table does not grow without bound. */
@Component
public class SnapshotRetentionJob {

  private static final Logger log = LoggerFactory.getLogger(SnapshotRetentionJob.class);

  private final AgentService agents;
  private final int retentionDays;

  public SnapshotRetentionJob(
      AgentService agents, @Value("${console.snapshot-retention-days:7}") int retentionDays) {
    this.agents = agents;
    this.retentionDays = retentionDays;
  }

  /** Runs hourly: snapshots older than the retention window are removed. */
  @Scheduled(fixedDelay = 3_600_000L, initialDelay = 600_000L)
  public void prune() {
    Instant cutoff = Instant.now().minus(Duration.ofDays(Math.max(1, retentionDays)));
    int removed = agents.prune(cutoff);
    if (removed > 0) {
      log.info("dropped {} snapshots older than {}", removed, cutoff);
    }
  }
}
