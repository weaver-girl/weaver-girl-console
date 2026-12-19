package io.github.weavergirl.console.config;

import io.github.weavergirl.console.auth.SessionAuthFilter;
import io.github.weavergirl.console.common.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * The console's one security rule: every {@code /api} call needs a signed-in member.
 *
 * <p>Sign-in is a bearer token issued by the GitHub flow, so there is no form login, no CSRF token
 * and no session cookie: the filter runs before the authorization check and turns a valid token
 * into an authenticated principal.
 */
@Configuration
@EnableConfigurationProperties(ConsoleProperties.class)
public class SecurityConfig {

  private final ConsoleProperties properties;

  public SecurityConfig(ConsoleProperties properties) {
    this.properties = properties;
  }

  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http, SessionAuthFilter sessionAuthFilter)
      throws Exception {
    http.csrf(csrf -> csrf.disable())
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth -> {
              auth.requestMatchers(
                      "/api/auth/github/status",
                      "/api/auth/github/start",
                      "/api/auth/github/callback")
                  .permitAll();
              auth.requestMatchers("/actuator/health", "/actuator/info").permitAll();
              auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                  .permitAll();
              auth.requestMatchers(HttpMethod.GET, "/api/auth/github/status").permitAll();
              if (properties.getSecurity().isRequireLogin()) {
                auth.requestMatchers("/api/**").authenticated();
              } else {
                auth.requestMatchers("/api/**").permitAll();
              }
              // No SPA is served from this process in the split deployment; a stray page request
              // gets a small notice rather than a login wall.
              auth.anyRequest().permitAll();
            })
        .exceptionHandling(
            ex ->
                ex.authenticationEntryPoint(
                        (request, response, authException) -> {
                          response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                          response.setContentType("application/json;charset=UTF-8");
                          response
                              .getWriter()
                              .write("{\"error\":\"请先登录\",\"code\":\"UNAUTHORIZED\"}");
                        })
                    .accessDeniedHandler(
                        (request, response, deniedException) -> {
                          response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                          response.setContentType("application/json;charset=UTF-8");
                          response
                              .getWriter()
                              .write("{\"error\":\"没有权限执行该操作\",\"code\":\"FORBIDDEN\"}");
                        }))
        .addFilterBefore(sessionAuthFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    String configured = properties.getSecurity().getFrontendBaseUrl();
    if (configured != null && !configured.isBlank()) {
      config.setAllowedOrigins(List.of(configured.trim()));
    } else {
      // Same-origin deployment (the frontend proxy forwards /api): no cross-origin caller exists
      // beyond a developer's Vite server.
      config.setAllowedOriginPatterns(
          List.of("http://localhost:*", "http://127.0.0.1:*"));
    }
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));
    config.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
