package io.github.weavergirl.console;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import io.github.weavergirl.console.agent.Agent;
import io.github.weavergirl.console.agent.AgentClient;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** The agent client against a real local HTTP server, including the auth header and failures. */
class AgentClientTest {

  private HttpServer server;

  @AfterEach
  void tearDown() {
    if (server != null) {
      server.stop(0);
      server = null;
    }
  }

  @Test
  void aGetReturnsTheBodyAndSendsTheToken() throws Exception {
    AtomicReference<String> auth = new AtomicReference<>();
    String base = start(200, "{\"status\":\"UP\"}", auth);
    Agent agent = new Agent("a", base, "test", "secret-token");
    AgentClient.AgentReply reply = new AgentClient().get(agent, "/status");
    assertTrue(reply.ok());
    assertEquals("{\"status\":\"UP\"}", reply.body());
    assertEquals("Bearer secret-token", auth.get());
  }

  @Test
  void aClientWithoutATokenSendsNoAuthorizationHeader() throws Exception {
    AtomicReference<String> auth = new AtomicReference<>("unset");
    String base = start(200, "{}", auth);
    Agent agent = new Agent("a", base, "test", null);
    new AgentClient().get(agent, "/status");
    assertNull(auth.get());
  }

  @Test
  void aNonSuccessStatusIsNotOkAndKeepsTheBody() throws Exception {
    String base = start(503, "{\"error\":\"down\"}", new AtomicReference<>());
    AgentClient.AgentReply reply = new AgentClient().get(new Agent("a", base, "t", null), "/status");
    assertFalse(reply.ok());
    assertEquals(503, reply.status());
    assertEquals("{\"error\":\"down\"}", reply.body());
  }

  @Test
  void anUnreachableAgentIsAFailureValueNotAnException() {
    Agent agent = new Agent("a", "http://127.0.0.1:1", "t", null);
    AgentClient.AgentReply reply = new AgentClient().get(agent, "/status");
    assertFalse(reply.ok());
    assertTrue(reply.error().startsWith("unreachable"), reply.error());
  }

  @Test
  void anAgentWithNoBaseUrlIsAFailure() {
    Agent agent = new Agent("a", " ", "t", null);
    assertFalse(new AgentClient().get(agent, "/status").ok());
  }

  private String start(int status, String body, AtomicReference<String> auth) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/status",
        exchange -> {
          auth.set(exchange.getRequestHeaders().getFirst("Authorization"));
          byte[] payload = body.getBytes(StandardCharsets.UTF_8);
          exchange.sendResponseHeaders(status, payload.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(payload);
          }
        });
    server.start();
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }
}
