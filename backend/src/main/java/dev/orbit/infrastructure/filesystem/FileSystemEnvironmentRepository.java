package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.orbit.domain.model.Environment;
import dev.orbit.domain.port.EnvironmentRepository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

public class FileSystemEnvironmentRepository implements EnvironmentRepository {

    public static final String DEFAULT_ENVIRONMENT_ID = "default";

    private static final String ENVIRONMENTS_DIRECTORY = "environments";
    private static final String ENVIRONMENT_FILE_EXTENSION = ".json";

    private final Path environmentsRoot;
    private final ObjectMapper objectMapper;

    public FileSystemEnvironmentRepository(Path storageRoot, ObjectMapper objectMapper) {
        this.environmentsRoot = storageRoot.resolve(ENVIRONMENTS_DIRECTORY);
        this.objectMapper = objectMapper.copy()
                .findAndRegisterModules()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public List<Environment> findAll() throws IOException {
        if (!Files.exists(environmentsRoot)) {
            return List.of(defaultEnvironment());
        }

        try (Stream<Path> paths = Files.list(environmentsRoot)) {
            List<Environment> environments = paths
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(ENVIRONMENT_FILE_EXTENSION))
                    .sorted(Comparator.comparing(Path::toString))
                    .map(this::readSafely)
                    .flatMap(Optional::stream)
                    .toList();
            return environments.isEmpty() ? List.of(defaultEnvironment()) : environments;
        }
    }

    @Override
    public Optional<Environment> findById(String id) throws IOException {
        String normalizedId = normalizeId(id);
        if (normalizedId.isBlank()) {
            return Optional.of(defaultEnvironment());
        }

        Path file = environmentFile(normalizedId);
        if (!Files.isRegularFile(file)) {
            return DEFAULT_ENVIRONMENT_ID.equals(normalizedId) ? Optional.of(defaultEnvironment()) : Optional.empty();
        }
        return readSafely(file);
    }

    @Override
    public Environment save(Environment environment) throws IOException {
        Environment normalized = normalizeEnvironment(environment);
        Files.createDirectories(environmentsRoot);

        Path target = environmentFile(normalized.id());
        Path temp = Files.createTempFile(environmentsRoot, "environment-", ".tmp");
        objectMapper.writeValue(temp.toFile(), normalized);
        moveAtomically(temp, target);
        return normalized;
    }

    private Environment normalizeEnvironment(Environment environment) {
        Environment safe = environment == null ? defaultEnvironment() : environment;
        String id = normalizeId(safe.id());
        String name = safe.name().isBlank() ? "Default" : safe.name();
        return new Environment(id, name, safe.variables());
    }

    private String normalizeId(String id) {
        return id == null || id.isBlank() ? DEFAULT_ENVIRONMENT_ID : id;
    }

    private Path environmentFile(String id) {
        return environmentsRoot.resolve(id + ENVIRONMENT_FILE_EXTENSION);
    }

    private Optional<Environment> readSafely(Path path) {
        try {
            return Optional.of(objectMapper.readValue(path.toFile(), Environment.class));
        } catch (IOException exception) {
            return Optional.empty();
        }
    }

    private Environment defaultEnvironment() {
        return new Environment(
                DEFAULT_ENVIRONMENT_ID,
                "Default",
                Map.of("baseUrl", "https://httpbin.org")
        );
    }

    private void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
