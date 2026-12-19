package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.common.ApiException;
import io.github.weavergirl.console.config.ConsoleProperties;
import io.github.weavergirl.console.user.ConsoleUser;
import io.github.weavergirl.console.user.ConsoleUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

/**
 * GitHub sign-in through the OAuth web flow, in three legs:
 *
 * <ol>
 *   <li>{@code GET /start} — issues a one-time state and redirects (or, for the SPA's fetch, hands
 *       back) the GitHub authorize URL.
 *   <li>{@code GET /callback} — GitHub sends the browser back with {@code code} + {@code state};
 *       the state is consumed once, the code is exchanged, the account is admitted or refused, and
 *       the session token is handed to the SPA in the URL fragment ({@code #token=…}) so it never
 *       reaches a server log or a Referer header.
 *   <li>The SPA reads the fragment, stores the token and strips it from the address bar.
 * </ol>
 */
@RestController
@RequestMapping("/api/auth/github")
public class GithubOAuthController {

  private static final Logger log = LoggerFactory.getLogger(GithubOAuthController.class);

  private final GithubOAuthClient github;
  private final GithubIdentityService identities;
  private final OAuthStateStore states;
  private final OAuthCallbackUrls urls;
  private final JwtService jwt;
  private final ConsoleUserRepository users;
  private final ConsoleProperties properties;

  public GithubOAuthController(
      GithubOAuthClient github,
      GithubIdentityService identities,
      OAuthStateStore states,
      OAuthCallbackUrls urls,
      JwtService jwt,
      ConsoleUserRepository users,
      ConsoleProperties properties) {
    this.github = github;
    this.identities = identities;
    this.states = states;
    this.urls = urls;
    this.jwt = jwt;
    this.users = users;
    this.properties = properties;
  }

  /** Whether this deployment has GitHub sign-in, and what a stranger may expect from it. */
  @GetMapping("/status")
  public Map<String, Object> status() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("configured", configured());
    body.put("requireVerifiedEmail", properties.getGithub().isRequireVerifiedEmail());
    body.put("allowList", properties.getGithub().hasAllowList());
    return body;
  }

  /**
   * Begins a sign-in. {@code relative=true} is for the SPA, which cannot follow a cross-origin
   * redirect from {@code fetch}: it reads {@code authorizationUrl} and navigates itself.
   */
  @GetMapping("/start")
  public Object start(
      HttpServletRequest request,
      HttpServletResponse response,
      @RequestParam(required = false) String next,
      @RequestParam(defaultValue = "false") boolean relative) {
    requireConfigured();
    identities.checkAttemptBudget(clientIp(request));
    String state = states.issue(OAuthCallbackUrls.sanitizeNext(next));
    String authorizeUrl = github.authorizeUrl(state, urls.callback(request));
    log.debug("GitHub sign-in started from {}", urls.origin(request));
    if (relative) {
      return Map.of("authorizationUrl", authorizeUrl);
    }
    return new RedirectView(authorizeUrl);
  }

  /**
   * GitHub's redirect back. Always answers with a browser redirect: to the SPA's fragment
   * handoff on success, or to its login page with a human-readable reason on failure.
   */
  @GetMapping("/callback")
  public void callback(
      HttpServletRequest request,
      HttpServletResponse response,
      @RequestParam(required = false) String code,
      @RequestParam(required = false) String state,
      @RequestParam(required = false) String error,
      @RequestParam(name = "error_description", required = false) String errorDescription)
      throws IOException {
    OAuthStateStore.State pending;
    try {
      pending = states.consume(state);
    } catch (ApiException badState) {
      redirect(response, urls.error(request, "oauth_state", badState.getMessage()));
      return;
    }
    if ("access_denied".equals(error)) {
      redirect(response, urls.error(request, "oauth_denied", "你在 GitHub 上取消了授权"));
      return;
    }
    if (error != null && !error.isBlank()) {
      redirect(
          response,
          urls.error(
              request,
              "oauth_error",
              errorDescription == null || errorDescription.isBlank()
                  ? "GitHub 授权失败：" + error
                  : errorDescription));
      return;
    }
    if (code == null || code.isBlank()) {
      redirect(response, urls.error(request, "oauth_no_code", "GitHub 没有返回授权码，请重试"));
      return;
    }
    try {
      GithubOAuthClient.Profile profile =
          github.profile(github.exchangeCode(code, urls.callback(request)));
      ConsoleUser user = identities.admit(profile);
      String token = jwt.issue(user.getId(), user.getLogin());
      String next = urls.signedInLanding(pending.next());
      redirect(
          response,
          urls.origin(request)
              + "/login#token="
              + enc(token)
              + "&next="
              + enc(next));
    } catch (ApiException refused) {
      log.info("GitHub sign-in refused: {}", refused.getMessage());
      redirect(response, urls.error(request, "oauth_refused", refused.getMessage()));
    } catch (RuntimeException failure) {
      log.warn("GitHub sign-in failed", failure);
      redirect(response, urls.error(request, "oauth_error", "登录失败，请稍后再试"));
    }
  }

  /** The signed-in member, for the SPA to render and to confirm the token still works. */
  @GetMapping("/me")
  public Map<String, Object> me() {
    Long id = SessionAuthFilter.currentGithubId();
    ConsoleUser user =
        id == null
            ? null
            : users.findById(id).orElse(null);
    if (user == null) {
      throw ApiException.unauthorized("请先登录");
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("id", user.getId());
    body.put("githubId", user.getGithubId());
    body.put("login", user.getLogin());
    body.put("name", user.getName());
    body.put("email", user.getEmail());
    body.put("avatarUrl", user.getAvatarUrl());
    body.put("lastLoginAt", user.getLastLoginAt());
    return body;
  }

  /** Ends the SPA's session; the token is stateless, so this only tells the browser to drop it. */
  @PostMapping("/logout")
  public Map<String, Object> logout() {
    return Map.of("signedOut", true);
  }

  private boolean configured() {
    return properties.getSecurity().isRequireLogin() && github.configured();
  }

  private void requireConfigured() {
    if (!configured()) {
      throw ApiException.unavailable(
          "GITHUB_NOT_CONFIGURED", "本部署没有配置 GitHub 登录（缺少 OAuth 应用凭据）");
    }
  }

  private static void redirect(HttpServletResponse response, String location) throws java.io.IOException {
    response.setStatus(HttpServletResponse.SC_FOUND);
    response.setHeader("Location", location);
    response.setHeader("Cache-Control", "no-store");
    response.setContentType("text/plain;charset=UTF-8");
    response.getWriter().write("Redirecting to " + location);
  }

  private static String clientIp(HttpServletRequest request) {
    String forwarded = request.getHeader("X-Forwarded-For");
    if (forwarded != null && !forwarded.isBlank()) {
      return forwarded.split(",")[0].trim();
    }
    return request.getRemoteAddr();
  }

  private static String enc(String value) {
    return value == null
        ? ""
        : java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
  }
}
