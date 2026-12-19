package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.common.Json;
import io.github.weavergirl.console.config.ConsoleProperties;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * The OAuth web-flow half of GitHub: authorize, exchange, profile.
 *
 * <p>For github.com the OAuth endpoints live on {@code github.com} itself; a GitHub Enterprise
 * host is derived from an {@code https://<host>/api/v3} api URL.
 */
@Component
public class GithubOAuthClient {

  private static final Pattern ENTERPRISE = Pattern.compile("https://([^/]+)/api/v3/?$");

  private final ConsoleProperties properties;
  private final HttpClient http =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(8))
          .followRedirects(HttpClient.Redirect.NORMAL)
          .build();

  public GithubOAuthClient(ConsoleProperties properties) {
    this.properties = properties;
  }

  public boolean configured() {
    return properties.getGithub().isConfigured();
  }

  /** {@code https://github.com} for github.com; the host from the enterprise base otherwise. */
  public String webHost() {
    String api = properties.getGithub().getApiUrl();
    if (api == null || api.isBlank()) {
      return "https://github.com";
    }
    Matcher matcher = ENTERPRISE.matcher(api.replaceAll("/+$", ""));
    if (matcher.matches()) {
      return "https://" + matcher.group(1);
    }
    return api.replaceAll("/+$", "");
  }

  public String apiHost() {
    String api = properties.getGithub().getApiUrl();
    return api == null || api.isBlank() ? "https://api.github.com" : api.replaceAll("/+$", "");
  }

  public List<String> scopes() {
    Set<String> out = new LinkedHashSet<>();
    String raw = properties.getGithub().getScopes();
    if (raw != null) {
      for (String part : raw.split("[,\\s]+")) {
        if (!part.isBlank()) {
          out.add(part.trim());
        }
      }
    }
    return List.copyOf(out);
  }

  public String authorizeUrl(String state, String redirectUri) {
    StringBuilder url =
        new StringBuilder(webHost())
            .append("/login/oauth/authorize")
            .append("?client_id=")
            .append(enc(properties.getGithub().getClientId()))
            .append("&redirect_uri=")
            .append(enc(redirectUri))
            .append("&state=")
            .append(enc(state));
    List<String> scopes = scopes();
    if (!scopes.isEmpty()) {
      url.append("&scope=").append(enc(String.join(" ", scopes)));
    }
    return url.toString();
  }

  /** A random 32-byte hex value for the OAuth {@code state}. */
  public static String newState() {
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    return java.util.HexFormat.of().formatHex(bytes);
  }

  /** Exchanges the one-time code for a token, used only for this sign-in and never stored. */
  public String exchangeCode(String code, String redirectUri) {
    String body =
        "client_id=" + enc(properties.getGithub().getClientId())
            + "&client_secret=" + enc(properties.getGithub().getClientSecret())
            + "&code=" + enc(code)
            + "&redirect_uri=" + enc(redirectUri);
    try {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create(webHost() + "/login/oauth/access_token"))
              .timeout(Duration.ofSeconds(15))
              .header("Accept", "application/json")
              .header("Content-Type", "application/x-www-form-urlencoded")
              .header("User-Agent", "weaver-girl-console")
              .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
              .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      com.fasterxml.jackson.databind.JsonNode node = io.github.weavergirl.console.common.Json.mapper().readTree(response.body());
      if (response.statusCode() >= 400 || node.has("error")) {
        String error = text(node, "error");
        String description = text(node, "error_description");
        throw io.github.weavergirl.console.common.ApiException.badRequest(
            "GitHub 拒绝了这次授权（" + (description != null ? description : error) + "），请重新登录");
      }
      String token = text(node, "access_token");
      if (token == null || token.isBlank()) {
        throw io.github.weavergirl.console.common.ApiException.badRequest(
            "GitHub 没有返回访问令牌，请重新登录");
      }
      return token;
    } catch (IOException | InterruptedException unreachable) {
      if (unreachable instanceof InterruptedException) {
        Thread.currentThread().interrupt();
      }
      throw io.github.weavergirl.console.common.ApiException.badRequest(
          "无法连接 GitHub 完成登录，请稍后再试");
    }
  }

  /** The authenticated account, its verified emails and its organisations. */
  public Profile profile(String token) {
    com.fasterxml.jackson.databind.JsonNode user = get(token, "/user");
    String id = text(user, "id");
    if (id == null) {
      throw io.github.weavergirl.console.common.ApiException.badRequest(
          "GitHub 未返回用户标识，请重新登录");
    }
    String email = null;
    boolean verified = false;
    try {
      com.fasterxml.jackson.databind.JsonNode emails = get(token, "/user/emails");
      if (emails != null && emails.isArray()) {
        for (com.fasterxml.jackson.databind.JsonNode entry : emails) {
          boolean eachVerified = entry.path("verified").asBoolean(false);
          boolean primary = entry.path("primary").asBoolean(false);
          String value = text(entry, "email");
          if (eachVerified && value != null && (email == null || primary)) {
            email = value;
            verified = true;
          }
        }
      }
    } catch (RuntimeException unavailable) {
      email = text(user, "email");
    }
    List<String> orgs = new java.util.ArrayList<>();
    try {
      com.fasterxml.jackson.databind.JsonNode memberships = get(token, "/user/orgs?per_page=100");
      if (memberships != null && memberships.isArray()) {
        for (com.fasterxml.jackson.databind.JsonNode org : memberships) {
          String login = text(org, "login");
          if (login != null) {
            orgs.add(login.toLowerCase());
          }
        }
      }
    } catch (RuntimeException unavailable) {
      // Sign-in does not require org membership.
    }
    return new Profile(
        id,
        text(user, "login"),
        text(user, "name"),
        email,
        verified,
        text(user, "avatar_url"),
        orgs);
  }

  private com.fasterxml.jackson.databind.JsonNode get(String token, String path) {
    try {
      HttpRequest request =
          HttpRequest.newBuilder(URI.create(apiHost() + path))
              .timeout(Duration.ofSeconds(15))
              .header("Accept", "application/vnd.github+json")
              .header("Authorization", "Bearer " + token)
              .header("User-Agent", "weaver-girl-console")
              .GET()
              .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() >= 400) {
        throw io.github.weavergirl.console.common.ApiException.badRequest(
            "GitHub 用户信息读取失败（HTTP " + response.statusCode() + "）");
      }
      return io.github.weavergirl.console.common.Json.mapper().readTree(response.body());
    } catch (IOException | InterruptedException unreachable) {
      if (unreachable instanceof InterruptedException) {
        Thread.currentThread().interrupt();
      }
      throw io.github.weavergirl.console.common.ApiException.badRequest(
          "无法连接 GitHub 读取用户信息，请稍后再试");
    }
  }

  private static String text(com.fasterxml.jackson.databind.JsonNode node, String field) {
    if (node == null) {
      return null;
    }
    com.fasterxml.jackson.databind.JsonNode value = node.get(field);
    return value == null || value.isNull() ? null : value.asText();
  }

  private static String enc(String value) {
    return value == null ? "" : URLEncoder.encode(value, StandardCharsets.UTF_8);
  }

  /** One GitHub account as the flow sees it. */
  public record Profile(
      String id,
      String login,
      String name,
      String email,
      boolean emailVerified,
      String avatarUrl,
      List<String> orgs) {}
}
