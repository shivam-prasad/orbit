package dev.orbit.domain.model;

import java.time.Instant;
import java.util.List;

public record RequestCollection(
        String id,
        String name,
        List<CollectionFolder> folders,
        List<ApiRequest> requests,
        Instant createdAt,
        Instant updatedAt
) {

    public RequestCollection {
        id = id == null ? "" : id;
        name = name == null ? "" : name;
        folders = folders == null ? List.of() : List.copyOf(folders);
        requests = requests == null ? List.of() : List.copyOf(requests);
    }

    public static RequestCollection empty(String id, String name, Instant now) {
        return new RequestCollection(id, name, List.of(), List.of(), now, now);
    }

    public RequestCollection withIdentity(String collectionId, Instant now) {
        Instant created = createdAt == null ? now : createdAt;
        return new RequestCollection(collectionId, name, folders, requests, created, now);
    }
}
