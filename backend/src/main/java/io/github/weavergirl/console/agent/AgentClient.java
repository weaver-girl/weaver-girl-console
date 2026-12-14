package io.github.weavergirl.console.agent;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.stereotype.Component;

/**
 * Talks to an agent's management REST API.
 *
 * <p>The console never reaches into an agent's JVM: everything it shows is what the agent itself
 * publishes at its management port. Each call is bounded (connect/read timeout) and failures are
 * reported as a value, not thrown, so a fleet page can show one unreachable agent next to the
 * healthy ones.
 */
@Component
public class AgentClient {

  private final HttpClient http =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(3))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  /**
   * GETs a path on an agent.
   *
   * @param agent the agent, whose base URL and optional token are used
   * @param path the path, for example {@code /status}
   * @return the reply, or a failure value
   */
  public AgentReply get(Agent agent, String path) {
    return send("GET", agent, path, null);
  }

  /**
   * POSTs a JSON body to an agent.
   *
   * @param agent the agent
   * @param path the path, for example {@code /ai/command}
   * @param body the JSON body
   * @return the reply, or a failure value
   */
  public AgentReply post(Agent agent, String path, String body) {
    return send("POST", agent, path, body);
  }

  private AgentReply send(String method, Agent agent, String path, String body) {
    String base = agent.getBaseUrl();
    if (base == null || base.isBlank()) {
      return AgentReply.failure("the agent has no base URL");
    }
    String url = (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + path;
    try {
      HttpRequest.Builder request =
          HttpRequest.newBuilder(URI.create(url))
              .timeout(Duration.ofSeconds(8))
              .header("Accept", "application/json")
              .method(
                  method,
                  body == null
                      ? HttpRequest.BodyPublishers.noBody()
                      : HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
      if (body != null) {
        request.header("Content-Type", "application/json");
      }
      if (agent.getAuthToken() != null) {
        request.header("Authorization", "Bearer " + agent.getAuthToken());
      }
      HttpResponse<String> response =
          http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      return new AgentReply(response.statusCode(), response.body(), null);
    } catch (IOException unreachable) {
      return AgentReply.failure("unreachable: " + unreachable.getClass().getSimpleName());
    } catch (RuntimeException malformed) {
      return AgentReply.failure("bad request: " + malformed.getClass().getSimpleName());
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      return AgentReply.failure("interrupted");
    }
  }

  /** One reply from an agent: a status, a body, or a failure reason. */
  public static final class AgentReply {
    private final int status;
    private final String body;
    private final String error;

    AgentReply(int status, String body, String error) {
      this.status = status;
      this.body = body;
      this.error = error;
    }

    static AgentReply failure(String error) {
      return new AgentReply(0, null, error);
    }

    /** @return the HTTP status, or 0 when the agent was unreachable */
    public int status() {
      return status;
    }

    /** @return the body, or null */
    public String body() {
      return body;
    }

    /** @return the failure reason, or null */
    public String error() {
      return error;
    }

    /** @return true when the reply is a 2xx */
    public boolean ok() {
      return error == null && status >= 200 && status < 300;
    }
  }
}
