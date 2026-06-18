package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.orbit.domain.model.RequestCollection;
import dev.orbit.domain.port.CollectionRepository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public class FileSystemCollectionRepository implements CollectionRepository {

    private static final String COLLECTION_FILE_NAME = "collection.json";

    private final Path collectionsRoot;
    private final ObjectMapper objectMapper;

    public FileSystemCollectionRepository(Path storageRoot, ObjectMapper objectMapper) {
        this.collectionsRoot = storageRoot.resolve("collections");
        this.objectMapper = objectMapper.copy()
                .findAndRegisterModules()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public List<RequestCollection> findAll() throws IOException {
        if (!Files.exists(collectionsRoot)) {
            return List.of();
        }

        try (Stream<Path> paths = Files.list(collectionsRoot)) {
            return paths
                    .filter(Files::isDirectory)
                    .map(path -> path.resolve(COLLECTION_FILE_NAME))
                    .filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(Path::toString))
                    .map(this::read)
                    .toList();
        }
    }

    @Override
    public Optional<RequestCollection> findById(String id) throws IOException {
        Path file = collectionFile(id);
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        return Optional.of(read(file));
    }

    @Override
    public RequestCollection save(RequestCollection collection) throws IOException {
        Path collectionDirectory = collectionsRoot.resolve(collection.id());
        Files.createDirectories(collectionDirectory);

        Path target = collectionDirectory.resolve(COLLECTION_FILE_NAME);
        Path temp = Files.createTempFile(collectionDirectory, "collection-", ".tmp");
        objectMapper.writeValue(temp.toFile(), collection);
        moveAtomically(temp, target);
        return collection;
    }

    @Override
    public void deleteById(String id) throws IOException {
        Path directory = collectionsRoot.resolve(id);
        if (!Files.exists(directory)) {
            return;
        }

        try (Stream<Path> paths = Files.walk(directory)) {
            List<Path> entries = paths.sorted(Comparator.reverseOrder()).toList();
            for (Path entry : entries) {
                Files.deleteIfExists(entry);
            }
        }
    }

    private Path collectionFile(String id) {
        return collectionsRoot.resolve(id).resolve(COLLECTION_FILE_NAME);
    }

    private RequestCollection read(Path path) {
        try {
            return objectMapper.readValue(path.toFile(), RequestCollection.class);
        } catch (IOException exception) {
            throw new UnreadableCollectionException(path, exception);
        }
    }

    private void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
