package dev.orbit.interfaces.rest;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.CollectionFolder;
import dev.orbit.domain.model.Environment;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;
import dev.orbit.domain.model.RequestCollection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "orbit.storage-root=${java.io.tmpdir}/orbit-api-test-${random.uuid}"
)
class ApiControllerIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @LocalServerPort
    private int port;

    @Test
    void healthEndpointReturnsUp() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/actuator/health",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("status", "UP");
    }

    @Test
    void collectionsCanBeListedAndSaved() {
        ResponseEntity<List<Map<String, Object>>> initialList = restTemplate.exchange(
                "/api/collections",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(initialList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(initialList.getBody()).isNotNull();

        RequestCollection collection = new RequestCollection(
                "",
                "Integration Collection",
                List.of(new CollectionFolder("", "Folder A", "", null, null)),
                List.of(),
                null,
                null
        );

        ResponseEntity<Map<String, Object>> saved = restTemplate.exchange(
                "/api/collections",
                HttpMethod.POST,
                jsonEntity(collection),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saved.getBody()).isNotNull();
        assertThat(saved.getBody().get("id")).asString().startsWith("col_");
        assertThat(saved.getBody()).containsEntry("name", "Integration Collection");

        ResponseEntity<List<Map<String, Object>>> afterSave = restTemplate.exchange(
                "/api/collections",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(afterSave.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(afterSave.getBody()).extracting(item -> item.get("name"))
                .contains("Integration Collection");
    }

    @Test
    void requestsCanBeExecutedThroughController() {
        ApiRequest request = new ApiRequest(
                "req_health",
                "Health",
                HttpVerb.GET,
                "http://127.0.0.1:" + port + "/actuator/health",
                List.of(KeyValue.enabled("X-Orbit-Test", "true")),
                List.of(KeyValue.enabled("probe", "true")),
                RequestBody.none(),
                "",
                null,
                null
        );

        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/requests/execute",
                HttpMethod.POST,
                jsonEntity(Map.of("request", request, "environment", Map.of())),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry("statusCode", 200);
        assertThat(response.getBody()).containsEntry("method", "GET");
        assertThat(response.getBody().get("resolvedUrl")).asString().contains("/actuator/health?probe=true");
        assertThat(response.getBody().get("body")).asString().contains("\"status\":\"UP\"");
    }

    @Test
    void environmentsCanBeListedSavedAndUsedForRequestExecution() {
        ResponseEntity<List<Map<String, Object>>> initialList = restTemplate.exchange(
                "/api/environments",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(initialList.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(initialList.getBody()).extracting(item -> item.get("id"))
                .contains("default");

        Environment environment = new Environment("local", "Local", Map.of(
                "baseUrl", "http://127.0.0.1:" + port,
                "probe", "environment"
        ));

        ResponseEntity<Map<String, Object>> saved = restTemplate.exchange(
                "/api/environments",
                HttpMethod.POST,
                jsonEntity(environment),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saved.getBody()).containsEntry("id", "local");
        assertThat(saved.getBody()).containsEntry("name", "Local");

        ApiRequest request = new ApiRequest(
                "req_environment",
                "Environment Probe",
                HttpVerb.GET,
                "{{baseUrl}}/actuator/health",
                List.of(),
                List.of(KeyValue.enabled("source", "{{probe}}")),
                RequestBody.none(),
                "",
                null,
                null
        );

        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/requests/execute",
                HttpMethod.POST,
                jsonEntity(Map.of("request", request, "environmentId", "local")),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("statusCode", 200);
        assertThat(response.getBody().get("resolvedUrl")).asString()
                .contains("/actuator/health?source=environment");
    }

    @Test
    void executedRequestsAreAddedToHistoryAndHistoryCanBeCleared() {
        restTemplate.delete("/api/history");

        ApiRequest request = new ApiRequest(
                "req_history",
                "History Probe",
                HttpVerb.GET,
                "http://127.0.0.1:" + port + "/actuator/health",
                List.of(KeyValue.enabled("X-Orbit-Test", "history")),
                List.of(),
                RequestBody.none(),
                "",
                null,
                null
        );

        ResponseEntity<Map<String, Object>> executed = restTemplate.exchange(
                "/api/requests/execute",
                HttpMethod.POST,
                jsonEntity(Map.of("request", request, "environment", Map.of())),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(executed.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<List<Map<String, Object>>> history = restTemplate.exchange(
                "/api/history",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(history.getBody()).isNotNull();
        assertThat(history.getBody()).hasSize(1);
        assertThat(history.getBody().get(0)).containsEntry("statusCode", 200);
        assertThat(history.getBody().get(0).get("request").toString()).contains("History Probe");

        ResponseEntity<Void> cleared = restTemplate.exchange(
                "/api/history",
                HttpMethod.DELETE,
                null,
                Void.class
        );

        assertThat(cleared.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<List<Map<String, Object>>> afterClear = restTemplate.exchange(
                "/api/history",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(afterClear.getBody()).isEmpty();
    }

    @Test
    void executedRequestsCanSkipHistory() {
        restTemplate.delete("/api/history");

        ApiRequest request = new ApiRequest(
                "req_no_history",
                "No History Probe",
                HttpVerb.GET,
                "http://127.0.0.1:" + port + "/actuator/health",
                List.of(),
                List.of(),
                RequestBody.none(),
                "",
                null,
                null
        );

        ResponseEntity<Map<String, Object>> executed = restTemplate.exchange(
                "/api/requests/execute",
                HttpMethod.POST,
                jsonEntity(Map.of(
                        "request", request,
                        "environment", Map.of(),
                        "saveToHistory", false
                )),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(executed.getStatusCode()).isEqualTo(HttpStatus.OK);

        ResponseEntity<List<Map<String, Object>>> history = restTemplate.exchange(
                "/api/history",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(history.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(history.getBody()).isEmpty();
    }

    @Test
    void curlCanBeImported() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/curl/import",
                HttpMethod.POST,
                jsonEntity(Map.of(
                        "command",
                        "curl -X POST 'https://api.example.com/users?active=true' -H 'Content-Type: application/json' --data-raw '{\"name\":\"Ada\"}'"
                )),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody()).containsEntry("method", "POST");
        assertThat(response.getBody()).containsEntry("url", "https://api.example.com/users");
        assertThat(response.getBody().get("body").toString()).contains("Ada");
    }

    @Test
    void curlCanBeExported() {
        ApiRequest request = new ApiRequest(
                "req_1",
                "Health",
                HttpVerb.GET,
                "https://api.example.com/health",
                List.of(KeyValue.enabled("Accept", "application/json")),
                List.of(KeyValue.enabled("probe", "true")),
                RequestBody.none(),
                "",
                null,
                null
        );

        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/curl/export",
                HttpMethod.POST,
                jsonEntity(request),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().get("command")).asString()
                .contains("curl --request GET")
                .contains("'https://api.example.com/health?probe=true'")
                .contains("--header 'Accept: application/json'");
    }

    @Test
    void apiErrorsUseStableJsonShapeWithoutStackTrace() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/curl/import",
                HttpMethod.POST,
                jsonEntity(Map.of("command", "not curl")),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsEntry("code", "bad_request");
        assertThat(response.getBody()).containsKey("message");
        assertThat(response.getBody()).doesNotContainKeys("trace", "exception");
    }

    @Test
    void apiCorsAllowsTauriNativeOrigin() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://tauri.localhost");
        headers.setAccessControlRequestMethod(HttpMethod.GET);

        ResponseEntity<Void> response = restTemplate.exchange(
                "/api/collections",
                HttpMethod.OPTIONS,
                new HttpEntity<>(headers),
                Void.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo("http://tauri.localhost");
    }

    private HttpEntity<Object> jsonEntity(Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return new HttpEntity<>(body, headers);
    }
}
