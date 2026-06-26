package dev.orbit.domain.model;

import java.time.Instant;

public record RequestHistoryEntry(
        String id,
        ApiRequest request,
        Instant executedAt,
        int statusCode
) {

    public RequestHistoryEntry {
        id = normalize(id);
        request = request == null ? new ApiRequest("", "", HttpVerb.GET, "", null, null, null, "", null, null) : request;
        executedAt = executedAt == null ? Instant.EPOCH : executedAt;
    }

    private static String normalize(String value) {
        return value == null ? "" : value;
    }
}
