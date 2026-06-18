package dev.orbit.domain.model;

import java.net.URI;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record PreparedRequest(
        HttpVerb method,
        URI uri,
        Map<String, String> headers,
        RequestBody body
) {

    public PreparedRequest {
        method = method == null ? HttpVerb.GET : method;
        headers = headers == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        body = body == null ? RequestBody.none() : body;
    }
}
