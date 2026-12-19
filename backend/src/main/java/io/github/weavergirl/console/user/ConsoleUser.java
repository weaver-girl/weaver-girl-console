package io.github.weavergirl.console.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * A person who signed in with GitHub.
 *
 * <p>There is no password: identity is proved by GitHub's OAuth flow every time, and the row only
 * remembers what the profile said at the last sign-in. Keyed by GitHub's numeric id, which a user
 * cannot rename; the login is kept for display and the allow-list check.
 */
@Entity
@Table(name = "console_user")
public class ConsoleUser {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "github_id", nullable = false, unique = true)
  private String githubId;

  @Column(nullable = false, length = 64)
  private String login;

  @Column(length = 128)
  private String name;

  @Column(length = 255)
  private String email;

  @Column(name = "avatar_url", length = 512)
  private String avatarUrl;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt = Instant.now();

  @Column(name = "last_login_at", nullable = false)
  private Instant lastLoginAt = Instant.now();

  protected ConsoleUser() {}

  public ConsoleUser(String githubId, String login) {
    this.githubId = githubId;
    this.login = login;
  }

  /** Refresh the profile snapshot; a login can be renamed, the numeric id cannot. */
  public void refreshProfile(String login, String name, String email, String avatarUrl) {
    this.login = login;
    this.name = name;
    this.email = email;
    this.avatarUrl = avatarUrl;
    this.lastLoginAt = Instant.now();
  }

  public Long getId() {
    return id;
  }

  public String getGithubId() {
    return githubId;
  }

  public String getLogin() {
    return login;
  }

  public String getName() {
    return name;
  }

  public String getEmail() {
    return email;
  }

  public String getAvatarUrl() {
    return avatarUrl;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getLastLoginAt() {
    return lastLoginAt;
  }
}
