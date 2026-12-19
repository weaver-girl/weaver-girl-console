package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.common.ApiException;
import io.github.weavergirl.console.config.ConsoleProperties;
import io.github.weavergirl.console.user.ConsoleUser;
import io.github.weavergirl.console.user.ConsoleUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admits a GitHub account to the console: refusals first, then create or refresh the row.
 *
 * <p>Every sign-in is a fresh proof of identity, so the row only tracks the profile. Admission is
 * closed unless the deployment allows it: an allow-list entry when one is configured, and a
 * GitHub-verified email otherwise.
 */
@Service
public class GithubIdentityService {

  private static final Logger log = LoggerFactory.getLogger(GithubIdentityService.class);
  private static final String ATTEMPT_PREFIX = "console:signin:attempt:";
  private static final long ATTEMPT_WINDOW_HOURS = 1;

  private final ConsoleUserRepository users;
  private final ConsoleProperties properties;
  private final StringRedisTemplate redis;

  public GithubIdentityService(
      ConsoleUserRepository users, ConsoleProperties properties, StringRedisTemplate redis) {
    this.users = users;
    this.properties = properties;
    this.redis = redis;
  }

  /** Counts sign-in starts per address; a flood is refused rather than retried forever. */
  public void checkAttemptBudget(String clientIp) {
    int limit = Math.max(1, properties.getGithub().getAttemptLimit());
    String key = ATTEMPT_PREFIX + (clientIp == null || clientIp.isBlank() ? "unknown" : clientIp);
    try {
      Long count = redis.opsForValue().increment(key);
      if (count != null && count == 1L) {
        redis.expire(key, java.time.Duration.ofHours(ATTEMPT_WINDOW_HOURS));
      }
      if (count != null && count > limit) {
        throw ApiException.tooManyRequests("登录尝试过于频繁，请稍后再试");
      }
    } catch (ApiException refused) {
      throw refused;
    } catch (RuntimeException redisDown) {
      // Without the counter the flow still works; a missing throttle must not block sign-in.
      log.debug("sign-in counter unavailable: {}", redisDown.getMessage());
    }
  }

  /**
   * The member behind the profile, created on first admitted sign-in.
   *
   * @throws ApiException when the account is not allowed in
   */
  @Transactional
  public ConsoleUser admit(GithubOAuthClient.Profile profile) {
    String login = profile.login() == null ? "" : profile.login();
    if (properties.getGithub().hasAllowList()) {
      boolean allowed =
          properties.getGithub().allowedLoginList().contains(login.toLowerCase());
      if (!allowed) {
        throw new ApiException(
            HttpStatus.FORBIDDEN.value(),
            "GITHUB_NOT_ALLOWED",
            "GitHub 账号 @" + login + " 不在本控制台的允许名单内，请联系管理员");
      }
    } else if (properties.getGithub().isRequireVerifiedEmail() && !profile.emailVerified()) {
      throw new ApiException(
          HttpStatus.FORBIDDEN.value(),
          "GITHUB_EMAIL_UNVERIFIED",
          "GitHub 账号 @" + login + " 的邮箱未验证，请先在 GitHub 上验证邮箱再登录");
    }
    ConsoleUser user =
        users.findByGithubId(profile.id()).orElseGet(() -> new ConsoleUser(profile.id(), login));
    user.refreshProfile(login, profile.name(), profile.email(), profile.avatarUrl());
    ConsoleUser saved = users.save(user);
    log.info("GitHub sign-in: @{} -> member #{}", login, saved.getId());
    return saved;
  }
}
