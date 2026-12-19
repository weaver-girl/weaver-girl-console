package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.config.ConsoleProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * The externally visible console origin, so the redirect GitHub sends the browser to is one this
 * deployment answers.
 *
 * <p>Behind a TLS-terminating proxy, {@code X-Forwarded-Proto} and {@code X-Forwarded-Host} decide;
 * {@code console.github.redirect-uri} overrides the callback entirely; {@code console.security
 * .frontend-base-url} pins the origin when the browser and the backend sit on different hosts
 * (the split frontend/backend deployment).
 */
@Component
public class OAuthCallbackUrls {

  private final ConsoleProperties properties;

  public OAuthCallbackUrls(ConsoleProperties properties) {
    this.properties = properties;
  }

  /** The scheme and host the browser used, or the configured frontend base URL. */
  public String origin(HttpServletRequest request) {
    String configured = properties.getSecurity().getFrontendBaseUrl();
    if (configured != null && !configured.isBlank()) {
      return trimSlash(configured);
    }
    String scheme = request.getHeader("X-Forwarded-Proto");
    if (scheme == null || scheme.isBlank()) {
      scheme = request.getScheme();
    }
    scheme = scheme.split(",")[0].trim().toLowerCase();
    String host = request.getHeader("X-Forwarded-Host");
    if (host == null || host.isBlank()) {
      host = request.getHeader("Host");
    }
    if (host == null || host.isBlank()) {
      host = request.getServerName() + ":" + request.getServerPort();
    }
    host = host.split(",")[0].trim();
    if (host.endsWith(":80") && "http".equals(scheme)) {
      host = host.substring(0, host.length() - 3);
    } else if (host.endsWith(":443") && "https".equals(scheme)) {
      host = host.substring(0, host.length() - 4);
    }
    return scheme + "://" + host;
  }

  /** The callback registered on the OAuth app. */
  public String callback(HttpServletRequest request) {
    String configured = properties.getGithub().getRedirectUri();
    if (configured != null && !configured.isBlank()) {
      return configured.trim();
    }
    return origin(request) + "/api/auth/github/callback";
  }

  /** Where a failed sign-in lands; the SPA's login page reads the reason from the query. */
  public String error(HttpServletRequest request, String code, String message) {
    return origin(request)
        + "/login?github="
        + enc(code)
        + "&message="
        + enc(message);
  }

  /** The SPA route to land on after a successful sign-in. */
  public String signedInLanding(String next) {
    return next == null || next.isBlank() ? "/" : next;
  }

  /**
   * Only a path that stays inside this console is a valid return target; {@code //host},
   * {@code https://host} and backslashes would make the post-login redirect leave the site.
   */
  public static boolean isSafePath(String value) {
    if (value == null || value.isBlank() || value.length() > 512) {
      return false;
    }
    if (!value.startsWith("/") || value.startsWith("//") || value.startsWith("/\\")) {
      return false;
    }
    return !value.contains("\\") && !value.contains("://");
  }

  public static String sanitizeNext(String value) {
    return isSafePath(value) ? value : null;
  }

  private static String trimSlash(String value) {
    String trimmed = value.trim();
    return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
  }

  private static String enc(String value) {
    return value == null
        ? ""
        : java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
  }
}
