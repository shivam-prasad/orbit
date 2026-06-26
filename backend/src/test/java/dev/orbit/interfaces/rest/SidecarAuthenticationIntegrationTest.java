package dev.orbit.interfaces.rest;

import dev.orbit.infrastructure.security.SidecarAuthenticationFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "orbit.storage-root=${java.io.tmpdir}/orbit-sidecar-auth-test-${random.uuid}",
                "orbit.sidecar-auth-token=test-sidecar-token"
        }
)
class SidecarAuthenticationIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void apiRequestWithoutTokenIsRejectedWhenSidecarAuthIsEnabled() {
        ResponseEntity<Map<String, Object>> response = restTemplate.exchange(
                "/api/collections",
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).containsEntry("code", "unauthorized");
        assertThat(response.getBody()).containsEntry("message", "Orbit sidecar authentication is required.");
        assertThat(response.getBody()).doesNotContainKeys("trace", "exception");
    }

    @Test
    void apiRequestWithTokenIsAcceptedWhenSidecarAuthIsEnabled() {
        ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(
                "/api/collections",
                HttpMethod.GET,
                authEntity(),
                new ParameterizedTypeReference<>() {
                }
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
    }

    @Test
    void healthEndpointDoesNotRequireSidecarToken() {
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

    private HttpEntity<Void> authEntity() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(SidecarAuthenticationFilter.TOKEN_HEADER, "test-sidecar-token");
        return new HttpEntity<>(headers);
    }
}
