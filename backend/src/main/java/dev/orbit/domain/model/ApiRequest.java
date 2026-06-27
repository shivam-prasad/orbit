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
        Instant updatedAt,
        String environmentId,
        Boolean saveToHistory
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
        environmentId = normalize(environmentId);
        saveToHistory = saveToHistory == null ? Boolean.TRUE : saveToHistory;
    }

    public ApiRequest(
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
        this(
                id,
                name,
                method,
                url,
                headers,
                queryParameters,
                body,
                folderId,
                createdAt,
                updatedAt,
                "",
                true
        );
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
                now,
                environmentId,
                saveToHistory
        );
    }

    private static String normalize(String value) {
        return value == null ? "" : value;
    }
}
