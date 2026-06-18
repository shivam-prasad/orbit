package dev.orbit.infrastructure.curl;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CurlCommandExporterTest {

    private final CurlCommandExporter exporter = new CurlCommandExporter();

    @Test
    void exportsRequestAsCurl() {
        ApiRequest request = new ApiRequest(
                "req_1",
                "Create User",
                HttpVerb.POST,
                "https://api.example.com/users",
                List.of(KeyValue.enabled("Content-Type", "application/json")),
                List.of(KeyValue.enabled("active", "true")),
                RequestBody.json("{\"name\":\"Ada\"}"),
                "",
                null,
                null
        );

        String command = exporter.export(request);

        assertTrue(command.contains("curl --request POST"));
        assertTrue(command.contains("'https://api.example.com/users?active=true'"));
        assertTrue(command.contains("--header 'Content-Type: application/json'"));
        assertTrue(command.contains("--data-raw '{\"name\":\"Ada\"}'"));
    }
}
