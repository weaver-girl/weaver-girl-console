package io.github.weavergirl.console.auth;

import com.fasterxml.jackson.core.type.TypeReference;
import io.github.weavergirl.console.common.ApiException;
import io.github.weavergirl.console.common.Json;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * One-time OAuth {@code state} values.
 *
 * <p>Redis carries the state when it is reachable (several instances then agree); when it is not,
 * a process-local map with the same TTL keeps a single-instance deployment working. A state is
 * read and deleted in one step, so a replayed callback cannot spend the same code twice.
 */
@Service
public class OAuthStateStore {

  private static final Logger log = LoggerFactory.getLogger(OAuthStateStore.class);
  private static final String PREFIX = "console:oauth:state:";
  private static final Duration STATE_TTL = Duration.ofMinutes(10);
  private static final int LOCAL_MAX_ENTRIES = 4096;

  private final StringRedisTemplate redis;
  private final Map<String, Expiring> local = new ConcurrentHashMap<>();

  public OAuthStateStore(StringRedisTemplate redis) {
    this.redis = redis;
  }

  /** What the callback does once the identity is known: where in the SPA to land. */
  public record State(String next) {}

  public String issue(String next) {
    String value = GithubOAuthClient.newState();
    String json = Json.write(new State(next));
    try {
      redis.opsForValue().set(PREFIX + value, json, STATE_TTL);
    } catch (RuntimeException redisDown) {
      log.debug("Redis unavailable for OAuth state: {}", redisDown.getMessage());
      prune();
      local.put(value, new Expiring(json, System.currentTimeMillis() + STATE_TTL.toMillis()));
    }
    return value;
  }

  /** Reads and removes a state; a second callback with it is refused as expired. */
  public State consume(String raw) {
    if (raw == null || raw.isBlank()) {
      throw expired();
    }
    String json = null;
    try {
      json = redis.opsForValue().getAndDelete(PREFIX + raw);
    } catch (RuntimeException redisDown) {
      log.debug("Redis unavailable for OAuth state: {}", redisDown.getMessage());
    }
    if (json == null) {
      prune();
      Expiring entry = local.remove(raw);
      if (entry != null && entry.expiresAt() > System.currentTimeMillis()) {
        json = entry.json();
      }
    }
    if (json == null) {
      throw expired();
    }
    try {
      Map<String, Object> object = Json.parseObject(json);
      Object next = object.get("next");
      return new State(next == null ? null : String.valueOf(next));
    } catch (RuntimeException bad) {
      throw expired();
    }
  }

  private void prune() {
    long now = System.currentTimeMillis();
    local.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
    if (local.size() > LOCAL_MAX_ENTRIES) {
      local.clear();
    }
  }

  private static ApiException expired() {
    return ApiException.badRequest("登录状态已失效或已被使用，请重新登录");
  }

  private record Expiring(String json, long expiresAt) {}
}
