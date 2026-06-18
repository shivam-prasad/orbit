package dev.orbit.application.usecase;

import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.CollectionFolder;
import dev.orbit.domain.model.RequestCollection;
import dev.orbit.domain.port.CollectionRepository;
import dev.orbit.domain.port.IdGenerator;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

public class SaveCollectionUseCase {

    private final CollectionRepository collectionRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public SaveCollectionUseCase(CollectionRepository collectionRepository, IdGenerator idGenerator, Clock clock) {
        this.collectionRepository = collectionRepository;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    public RequestCollection save(RequestCollection collection) {
        Instant now = clock.instant();
        String collectionId = collection.id().isBlank() ? idGenerator.newId("col") : collection.id();

        List<CollectionFolder> folders = collection.folders().stream()
                .map(folder -> folder.id().isBlank() ? folder.withIdentity(idGenerator.newId("fld"), now) : folder.withIdentity(folder.id(), now))
                .toList();

        List<ApiRequest> requests = collection.requests().stream()
                .map(request -> request.id().isBlank() ? request.withIdentity(idGenerator.newId("req"), now) : request.withIdentity(request.id(), now))
                .toList();

        RequestCollection normalized = new RequestCollection(
                collectionId,
                collection.name().isBlank() ? "Untitled Collection" : collection.name(),
                folders,
                requests,
                collection.createdAt() == null ? now : collection.createdAt(),
                now
        );

        try {
            return collectionRepository.save(normalized);
        } catch (IOException exception) {
            throw new CollectionPersistenceException("Unable to save collection.", exception);
        }
    }
}
