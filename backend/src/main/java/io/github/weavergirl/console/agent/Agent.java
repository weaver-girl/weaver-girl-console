package io.github.weavergirl.console.agent;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** An agent instance the console polls and controls. */
@Entity
@Table(name = "agent")
public class Agent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 128)
  private String name;

  /** The management API base URL, for example {@code http://10.0.0.12:9402}. */
  @Column(name = "base_url", nullable = false, length = 512)
  private String baseUrl;

  @Column(nullable = false, length = 64)
  private String environment = "default";

  /**
   * The agent's {@code endpointAuthToken}. Encrypted at rest is out of scope for the first cut; the
   * column exists so a token-bearing agent can be registered. It is never returned to a browser.
   */
  @Column(name = "auth_token", length = 512)
  private String authToken;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt = Instant.now();

  protected Agent() {}

  public Agent(String name, String baseUrl, String environment, String authToken) {
    this.name = name;
    this.baseUrl = baseUrl;
    this.environment = environment == null || environment.isBlank() ? "default" : environment;
    this.authToken = authToken == null || authToken.isBlank() ? null : authToken;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getBaseUrl() {
    return baseUrl;
  }

  public String getEnvironment() {
    return environment;
  }

  public String getAuthToken() {
    return authToken;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public void touch() {
    this.updatedAt = Instant.now();
  }

  public void rename(String name, String baseUrl, String environment, String authToken) {
    this.name = name;
    this.baseUrl = baseUrl;
    this.environment = environment == null || environment.isBlank() ? "default" : environment;
    this.authToken = authToken == null || authToken.isBlank() ? null : authToken;
    touch();
  }
}
