package dev.orbit.domain.model;

import java.time.Instant;

public record CollectionFolder(
        String id,
        String name,
        String parentFolderId,
        Instant createdAt,
        Instant updatedAt
) {

    public CollectionFolder {
        id = id == null ? "" : id;
        name = name == null ? "" : name;
        parentFolderId = parentFolderId == null ? "" : parentFolderId;
    }

    public CollectionFolder withIdentity(String folderId, Instant now) {
        Instant created = createdAt == null ? now : createdAt;
        return new CollectionFolder(folderId, name, parentFolderId, created, now);
    }
}
