package dev.orbit.domain.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record RequestExecutionResult(
        String resolvedUrl,
        HttpVerb method,
        int statusCode,
        Map<String, List<String>> headers,
        String body,
        long responseTimeMs,
        long responseSizeBytes
) {

    public RequestExecutionResult {
        resolvedUrl = resolvedUrl == null ? "" : resolvedUrl;
        headers = copyHeaders(headers);
        body = body == null ? "" : body;
    }

    private static Map<String, List<String>> copyHeaders(Map<String, List<String>> source) {
        if (source == null || source.isEmpty()) {
            return Map.of();
        }
        Map<String, List<String>> copy = new LinkedHashMap<>();
        source.forEach((key, values) -> copy.put(key, values == null ? List.of() : List.copyOf(values)));
        return Collections.unmodifiableMap(copy);
    }
}
