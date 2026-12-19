package io.github.weavergirl.console.auth;

import io.github.weavergirl.console.config.ConsoleProperties;
import io.github.weavergirl.console.user.ConsoleUser;
import io.github.weavergirl.console.user.ConsoleUserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Accepts the console session token ({@code Authorization: Bearer <jwt>}).
 *
 * <p>The SPA stores the token it was handed in the URL fragment after sign-in; every API call
 * carries it here, and the filter resolves it to the member row.
 */
@Component
public class SessionAuthFilter extends OncePerRequestFilter {

  private final JwtService jwtService;
  private final ConsoleUserRepository users;

  public SessionAuthFilter(JwtService jwtService, ConsoleUserRepository users) {
    this.jwtService = jwtService;
    this.users = users;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (SecurityContextHolder.getContext().getAuthentication() == null) {
      String header = request.getHeader("Authorization");
      if (header != null && header.startsWith("Bearer ")) {
        authenticateJwt(header.substring("Bearer ".length()).trim());
      }
    }
    chain.doFilter(request, response);
  }

  private void authenticateJwt(String raw) {
    Claims claims;
    try {
      claims = jwtService.parse(raw);
    } catch (RuntimeException forgedOrExpired) {
      return;
    }
    Long id;
    try {
      id = Long.parseLong(claims.getSubject());
    } catch (NumberFormatException notAnId) {
      return;
    }
    ConsoleUser user = users.findById(id).orElse(null);
    if (user == null) {
      return;
    }
    List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
    // The principal is the member row's id, which is what the token's subject and every
    // controller's lookup use. The GitHub id is a different number and is never a key here.
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(user.getId(), null, authorities));
  }

  /** The member id a controller reads out of the authenticated principal, or null. */
  public static Long currentUserId() {
    Object principal = SecurityContextHolder.getContext().getAuthentication() == null
        ? null
        : SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    if (principal instanceof Long id) {
      return id;
    }
    if (principal instanceof String text) {
      try {
        return Long.parseLong(text);
      } catch (NumberFormatException no) {
        return null;
      }
    }
    return null;
  }
}
