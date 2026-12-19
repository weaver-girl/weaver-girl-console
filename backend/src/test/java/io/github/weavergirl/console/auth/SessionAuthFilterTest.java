package io.github.weavergirl.console.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.weavergirl.console.config.ConsoleProperties;
import io.github.weavergirl.console.user.ConsoleUser;
import io.github.weavergirl.console.user.ConsoleUserRepository;
import java.lang.reflect.Proxy;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * A session token resolves to the member <em>row id</em>, never the GitHub numeric id.
 *
 * <p>The real bug this guards: the filter once put {@code user.getGithubId()} in the principal
 * while every controller looked the member up by row id, so a valid session answered 401 from
 * {@code /me} and the SPA threw the token away right after a successful sign-in.
 */
class SessionAuthFilterTest {

  @Test
  void aValidTokenAuthenticatesAsTheRowIdNotTheGithubId() throws Exception {
    ConsoleUser member = new ConsoleUser("12819457", "CC11001100");
    setRowId(member, 1L);
    // The row id (1) and the GitHub id (12819457) differ by construction: a filter that swaps
    // them authenticates nobody, which is exactly the bug.
    ConsoleUserRepository users =
        (ConsoleUserRepository)
            Proxy.newProxyInstance(
                ConsoleUserRepository.class.getClassLoader(),
                new Class<?>[] {ConsoleUserRepository.class},
                (proxy, method, args) -> {
                  if ("findById".equals(method.getName()) && "1".equals(String.valueOf(args[0]))) {
                    return Optional.of(member);
                  }
                  if ("findById".equals(method.getName())) {
                    return Optional.empty();
                  }
                  if ("findByGithubId".equals(method.getName())) {
                    return Optional.of(member);
                  }
                  return null;
                });

    ConsoleProperties properties = new ConsoleProperties();
    properties.getJwt().setSecret("0123456789abcdef0123456789abcdef");
    properties.getSecurity().setRequireLogin(true);
    JwtService jwt = new JwtService(properties);
    jwt.init();
    String token = jwt.issue(1L, "CC11001100");

    SessionAuthFilter filter = new SessionAuthFilter(jwt, users);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/auth/github/me");
    request.addHeader("Authorization", "Bearer " + token);
    MockHttpServletResponse response = new MockHttpServletResponse();
    SecurityContextHolder.clearContext();
    try {
      filter.doFilter(request, response, (req, res) -> {});
      assertEquals(
          1L,
          SessionAuthFilter.currentUserId(),
          "the principal must be the member row id the controllers look up");
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  /** Test-only: the entity has no setter for the generated id. */
  private static void setRowId(ConsoleUser user, Long id) throws Exception {
    var field = ConsoleUser.class.getDeclaredField("id");
    field.setAccessible(true);
    field.set(user, id);
  }
}
