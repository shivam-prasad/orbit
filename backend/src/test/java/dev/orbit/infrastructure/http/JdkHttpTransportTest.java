package dev.orbit.infrastructure.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.HttpResponseData;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestBody;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JdkHttpTransportTest {

    private HttpServer server;
    private ExecutorService executor;
    private JdkHttpTransport transport;
    private CapturedRequest capturedRequest;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext("/echo", this::echo);
        server.createContext("/created", exchange -> respond(exchange, 201, "created"));
        server.createContext("/error", exchange -> respond(exchange, 422, "invalid"));
        server.createContext("/slow", this::slow);
        server.start();
        transport = new JdkHttpTransport(HttpClient.newHttpClient(), Duration.ofSeconds(2));
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
        if (executor != null) {
            executor.shutdownNow();
        }
    }

    @Test
    void executesGetRequest() throws Exception {
        HttpResponseData response = transport.execute(new PreparedRequest(
                HttpVerb.GET,
                uri("/echo"),
                Map.of(),
                RequestBody.none()
        ));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("GET /echo");
        assertThat(capturedRequest.method()).isEqualTo("GET");
    }

    @Test
    void sendsPostJsonBody() throws Exception {
        HttpResponseData response = transport.execute(new PreparedRequest(
                HttpVerb.POST,
                uri("/echo"),
                Map.of(),
                RequestBody.json("{\"name\":\"Ada\"}")
        ));

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(capturedRequest.method()).isEqualTo("POST");
        assertThat(capturedRequest.body()).isEqualTo("{\"name\":\"Ada\"}");
        assertThat(capturedRequest.header("Content-type").get(0)).startsWith("application/json");
    }

    @Test
    void sendsCustomHeaders() throws Exception {
        transport.execute(new PreparedRequest(
                HttpVerb.GET,
                uri("/echo"),
                Map.of("X-Orbit-Test", "true"),
                RequestBody.none()
        ));

        assertThat(capturedRequest.header("X-orbit-test")).containsExactly("true");
    }

    @Test
    void preservesQueryParamsInRequestUri() throws Exception {
        transport.execute(new PreparedRequest(
                HttpVerb.GET,
                uri("/echo?active=true&name=Ada%20Lovelace"),
                Map.of(),
                RequestBody.none()
        ));

        assertThat(capturedRequest.query()).isEqualTo("active=true&name=Ada%20Lovelace");
    }

    @Test
    void returnsNon2xxResponsesWithoutThrowing() throws Exception {
        HttpResponseData response = transport.execute(new PreparedRequest(
                HttpVerb.GET,
                uri("/error"),
                Map.of(),
                RequestBody.none()
        ));

        assertThat(response.statusCode()).isEqualTo(422);
        assertThat(response.body()).isEqualTo("invalid");
        assertThat(response.sizeBytes()).isEqualTo("invalid".getBytes(StandardCharsets.UTF_8).length);
    }

    @Test
    void surfacesTimeoutsAsIoErrors() {
        JdkHttpTransport shortTimeoutTransport = new JdkHttpTransport(HttpClient.newHttpClient(), Duration.ofMillis(120));

        assertThatThrownBy(() -> shortTimeoutTransport.execute(new PreparedRequest(
                HttpVerb.GET,
                uri("/slow"),
                Map.of(),
                RequestBody.none()
        )))
                .isInstanceOf(HttpTimeoutException.class);
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + path);
    }

    private void echo(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        capturedRequest = new CapturedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestURI().getRawQuery(),
                exchange.getRequestHeaders(),
                body
        );
        respond(exchange, 200, exchange.getRequestMethod() + " " + exchange.getRequestURI());
    }

    private void slow(HttpExchange exchange) throws IOException {
        try {
            Thread.sleep(500);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        respond(exchange, 200, "slow");
    }

    private void respond(HttpExchange exchange, int statusCode, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private record CapturedRequest(
            String method,
            String path,
            String query,
            Map<String, List<String>> headers,
            String body
    ) {

        List<String> header(String name) {
            return headers.getOrDefault(name, List.of());
        }
    }
}
