package dev.orbit.application.service;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestBody;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RequestPreparationServiceTest {

    private final RequestPreparationService service = new RequestPreparationService(new EnvironmentVariableResolver());

    @Test
    void resolvesVariablesAcrossUrlHeadersQueryAndBody() {
        ApiRequest request = new ApiRequest(
                "req_1",
                "Get User",
                HttpVerb.POST,
                "{{baseUrl}}/users/{{userId}}",
                List.of(KeyValue.enabled("Authorization", "Bearer {{token}}")),
                List.of(KeyValue.enabled("expand", "roles")),
                RequestBody.json("{\"id\":\"{{userId}}\"}"),
                "",
                null,
                null
        );

        PreparedRequest prepared = service.prepare(request, Map.of(
                "baseUrl", "https://api.example.com",
                "userId", "42",
                "token", "secret"
        ));

        assertEquals("https://api.example.com/users/42?expand=roles", prepared.uri().toString());
        assertEquals("Bearer secret", prepared.headers().get("Authorization"));
        assertEquals("{\"id\":\"42\"}", prepared.body().raw());
    }
}
