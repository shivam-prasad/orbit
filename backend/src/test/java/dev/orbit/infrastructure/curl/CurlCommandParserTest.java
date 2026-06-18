package dev.orbit.infrastructure.curl;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.BodyType;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.port.IdGenerator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CurlCommandParserTest {

    private final IdGenerator idGenerator = prefix -> prefix + "_fixed";
    private final CurlCommandParser parser = new CurlCommandParser(idGenerator);

    @Test
    void importsJsonCurlCommand() {
        ApiRequest request = parser.parse(
                "curl -X POST 'https://api.example.com/users?active=true' "
                        + "-H 'Content-Type: application/json' "
                        + "-H 'Authorization: Bearer {{token}}' "
                        + "--data-raw '{\"name\":\"Ada\"}'"
        );

        assertEquals("req_fixed", request.id());
        assertEquals(HttpVerb.POST, request.method());
        assertEquals("https://api.example.com/users", request.url());
        assertEquals("active", request.queryParameters().get(0).key());
        assertEquals("true", request.queryParameters().get(0).value());
        assertEquals(BodyType.JSON, request.body().type());
        assertEquals("{\"name\":\"Ada\"}", request.body().raw());
    }

    @Test
    void importsUrlEncodedBody() {
        ApiRequest request = parser.parse(
                "curl 'https://api.example.com/login' "
                        + "-H 'Content-Type: application/x-www-form-urlencoded' "
                        + "--data 'email=ada%40example.com&active=true'"
        );

        assertEquals(HttpVerb.POST, request.method());
        assertEquals(BodyType.X_WWW_FORM_URLENCODED, request.body().type());
        assertEquals("email", request.body().formData().get(0).key());
        assertEquals("ada@example.com", request.body().formData().get(0).value());
    }
}
