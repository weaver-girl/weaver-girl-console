package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.common.ApiException;
import io.github.weavergirl.console.config.ConsoleProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Issues and verifies the console's session tokens. */
@Component
public class JwtService {

  private static final Logger log = LoggerFactory.getLogger(JwtService.class);

  private final ConsoleProperties properties;
  private SecretKey key;
  private Duration ttl;

  public JwtService(ConsoleProperties properties) {
    this.properties = properties;
  }

  @PostConstruct
  void init() {
    String secret = properties.getJwt().getSecret();
    byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
    if (bytes.length < 32) {
      if (properties.getSecurity().isRequireLogin()) {
        throw new IllegalStateException(
            "console.jwt.secret must be at least 32 bytes (set CONSOLE_JWT_SECRET)");
      }
      // A local run with login disabled still needs a key to sign its no-op session.
      bytes = new byte[32];
      new java.security.SecureRandom().nextBytes(bytes);
      log.warn("console.jwt.secret is unset; generated an ephemeral key (sessions end on restart)");
    }
    this.key = Keys.hmacShaKeyFor(bytes);
    String raw = properties.getJwt().getTtl();
    this.ttl = raw == null || raw.isBlank() ? Duration.ofHours(12) : parseTtl(raw);
  }

  private static Duration parseTtl(String raw) {
    String value = raw.trim().toLowerCase();
    try {
      if (value.endsWith("h")) {
        return Duration.ofHours(Long.parseLong(value.substring(0, value.length() - 1)));
      }
      if (value.endsWith("m")) {
        return Duration.ofMinutes(Long.parseLong(value.substring(0, value.length() - 1)));
      }
      if (value.endsWith("d")) {
        return Duration.ofDays(Long.parseLong(value.substring(0, value.length() - 1)));
      }
      return Duration.parse("PT" + value.toUpperCase());
    } catch (RuntimeException bad) {
      throw new IllegalStateException("console.jwt.ttl is not a duration: " + raw);
    }
  }

  public String issue(Long userId, String login) {
    Instant now = Instant.now();
    return Jwts.builder()
        .subject(String.valueOf(userId))
        .claim("login", login)
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(ttl)))
        .signWith(key)
        .compact();
  }

  public Claims parse(String token) {
    try {
      return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    } catch (Exception expiredOrForged) {
      throw ApiException.unauthorized("会话已失效，请重新登录");
    }
  }
}
