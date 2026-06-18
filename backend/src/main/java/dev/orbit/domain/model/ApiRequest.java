package dev.orbit.domain.model;

import java.time.Instant;
import java.util.List;

public record ApiRequest(
        String id,
        String name,
        HttpVerb method,
        String url,
        List<KeyValue> headers,
        List<KeyValue> queryParameters,
        RequestBody body,
        String folderId,
        Instant createdAt,
        Instant updatedAt
) {

    public ApiRequest {
        id = normalize(id);
        name = normalize(name);
        method = method == null ? HttpVerb.GET : method;
        url = normalize(url);
        headers = headers == null ? List.of() : List.copyOf(headers);
        queryParameters = queryParameters == null ? List.of() : List.copyOf(queryParameters);
        body = body == null ? RequestBody.none() : body;
        folderId = normalize(folderId);
    }

    public ApiRequest withIdentity(String requestId, Instant now) {
        Instant created = createdAt == null ? now : createdAt;
        return new ApiRequest(
                requestId,
                name,
                method,
                url,
                headers,
                queryParameters,
                body,
                folderId,
                created,
                now
        );
    }

    private static String normalize(String value) {
        return value == null ? "" : value;
    }
}
