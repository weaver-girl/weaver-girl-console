package io.github.weavergirl.console.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Everything the console reads from the environment, in one place. */
@ConfigurationProperties(prefix = "console")
public class ConsoleProperties {

  /** Bearer token an agent's management API was started with, when it has one. */
  private String agentToken = "";

  /** How long a fetched snapshot stays in the database before retention drops it. */
  private int snapshotRetentionDays = 7;

  /** How often the fleet is polled, in milliseconds. */
  private long pollIntervalMs = 30_000;

  /** How often each agent's decision ring is pulled, in milliseconds. */
  private long aiPullIntervalMs = 60_000;

  private Jwt jwt = new Jwt();

  private Github github = new Github();

  private Security security = new Security();

  public String getAgentToken() {
    return agentToken;
  }

  public void setAgentToken(String agentToken) {
    this.agentToken = agentToken;
  }

  public int getSnapshotRetentionDays() {
    return snapshotRetentionDays;
  }

  public void setSnapshotRetentionDays(int snapshotRetentionDays) {
    this.snapshotRetentionDays = snapshotRetentionDays;
  }

  public long getPollIntervalMs() {
    return pollIntervalMs;
  }

  public void setPollIntervalMs(long pollIntervalMs) {
    this.pollIntervalMs = pollIntervalMs;
  }

  public long getAiPullIntervalMs() {
    return aiPullIntervalMs;
  }

  public void setAiPullIntervalMs(long aiPullIntervalMs) {
    this.aiPullIntervalMs = aiPullIntervalMs;
  }

  public Jwt getJwt() {
    return jwt;
  }

  public void setJwt(Jwt jwt) {
    this.jwt = jwt;
  }

  public Github getGithub() {
    return github;
  }

  public void setGithub(Github github) {
    this.github = github;
  }

  public Security getSecurity() {
    return security;
  }

  public void setSecurity(Security security) {
    this.security = security;
  }

  /** Session signing. An empty secret is accepted only when sign-in is disabled. */
  public static class Jwt {
    private String secret = "";
    private String ttl = "12h";

    public String getSecret() {
      return secret;
    }

    public void setSecret(String secret) {
      this.secret = secret;
    }

    public String getTtl() {
      return ttl;
    }

    public void setTtl(String ttl) {
      this.ttl = ttl;
    }
  }

  /**
   * GitHub OAuth sign-in.
   *
   * <p>For github.com the OAuth endpoints live on {@code github.com} itself; a GitHub Enterprise
   * host is configured through {@code api-url = https://<host>/api/v3}.
   */
  public static class Github {
    private String clientId = "";
    private String clientSecret = "";
    private String apiUrl = "";
    /** Overrides the derived callback; set it when TLS ends behind a proxy that forwards no headers. */
    private String redirectUri = "";
    /** Comma list of GitHub logins allowed in; empty means any account with a verified email. */
    private String allowedLogins = "";
    /** Refuse an account whose email GitHub has not marked verified. */
    private boolean requireVerifiedEmail = true;
    /** OAuth scopes; sign-in needs only read:user and user:email. */
    private String scopes = "read:user user:email";
    /** Failed sign-in starts allowed per address per hour. */
    private int attemptLimit = 20;

    public boolean isConfigured() {
      return clientId != null
          && !clientId.isBlank()
          && clientSecret != null
          && !clientSecret.isBlank();
    }

    /** True when every sign-in must be on the allow-list. */
    public boolean hasAllowList() {
      return allowedLogins != null && !allowedLogins.isBlank();
    }

    public List<String> allowedLoginList() {
      List<String> list = new ArrayList<>();
      if (allowedLogins == null || allowedLogins.isBlank()) {
        return list;
      }
      for (String part : allowedLogins.split(",")) {
        String value = part.trim().toLowerCase();
        if (!value.isEmpty()) {
          list.add(value);
        }
      }
      return list;
    }

    public String getClientId() {
      return clientId;
    }

    public void setClientId(String clientId) {
      this.clientId = clientId;
    }

    public String getClientSecret() {
      return clientSecret;
    }

    public void setClientSecret(String clientSecret) {
      this.clientSecret = clientSecret;
    }

    public String getApiUrl() {
      return apiUrl;
    }

    public void setApiUrl(String apiUrl) {
      this.apiUrl = apiUrl;
    }

    public String getRedirectUri() {
      return redirectUri;
    }

    public void setRedirectUri(String redirectUri) {
      this.redirectUri = redirectUri;
    }

    public String getAllowedLogins() {
      return allowedLogins;
    }

    public void setAllowedLogins(String allowedLogins) {
      this.allowedLogins = allowedLogins;
    }

    public boolean isRequireVerifiedEmail() {
      return requireVerifiedEmail;
    }

    public void setRequireVerifiedEmail(boolean requireVerifiedEmail) {
      this.requireVerifiedEmail = requireVerifiedEmail;
    }

    public String getScopes() {
      return scopes;
    }

    public void setScopes(String scopes) {
      this.scopes = scopes;
    }

    public int getAttemptLimit() {
      return attemptLimit;
    }

    public void setAttemptLimit(int attemptLimit) {
      this.attemptLimit = attemptLimit;
    }
  }

  public static class Security {
    /**
     * Require a signed-in session for every /api call. Keep it true in production; a local run
     * that has no OAuth app yet may turn it off to work on the pages.
     */
    private boolean requireLogin = true;

    /** Where a browser may return to after sign-in; only that origin is trusted for the callback. */
    private String frontendBaseUrl = "";

    public boolean isRequireLogin() {
      return requireLogin;
    }

    public void setRequireLogin(boolean requireLogin) {
      this.requireLogin = requireLogin;
    }

    public String getFrontendBaseUrl() {
      return frontendBaseUrl;
    }

    public void setFrontendBaseUrl(String frontendBaseUrl) {
      this.frontendBaseUrl = frontendBaseUrl;
    }
  }
}
