package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.orbit.domain.model.Environment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FileSystemEnvironmentRepositoryTest {

    @TempDir
    private Path storageRoot;

    private FileSystemEnvironmentRepository repository;

    @BeforeEach
    void setUp() {
        repository = new FileSystemEnvironmentRepository(storageRoot, new ObjectMapper());
    }

    @Test
    void missingEnvironmentStorageReturnsDefaultEnvironment() throws Exception {
        assertThat(repository.findAll()).singleElement()
                .satisfies(environment -> {
                    assertThat(environment.id()).isEqualTo("default");
                    assertThat(environment.name()).isEqualTo("Default");
                    assertThat(environment.variables()).containsEntry("baseUrl", "https://httpbin.org");
                });

        assertThat(repository.findById("default")).isPresent();
    }

    @Test
    void savesAndLoadsEnvironment() throws Exception {
        repository.save(new Environment("default", "Local", Map.of(
                "baseUrl", "http://localhost:8080",
                "token", "secret"
        )));

        Environment loaded = repository.findById("default").orElseThrow();

        assertThat(loaded.name()).isEqualTo("Local");
        assertThat(loaded.variables()).containsEntry("baseUrl", "http://localhost:8080");
        assertThat(loaded.variables()).containsEntry("token", "secret");
        assertThat(storageRoot.resolve("environments").resolve("default.json")).exists();
    }

    @Test
    void blankIdIsSavedAsDefaultEnvironment() throws Exception {
        Environment saved = repository.save(new Environment("", "", Map.of("userId", "42")));

        assertThat(saved.id()).isEqualTo("default");
        assertThat(saved.name()).isEqualTo("Default");
        assertThat(repository.findById("default")).hasValueSatisfying(environment ->
                assertThat(environment.variables()).containsEntry("userId", "42")
        );
    }

    @Test
    void corruptEnvironmentFileIsIgnoredSafely() throws Exception {
        Path environmentFile = storageRoot.resolve("environments").resolve("broken.json");
        Files.createDirectories(environmentFile.getParent());
        Files.writeString(environmentFile, "{not-json");

        assertThat(repository.findAll()).singleElement()
                .satisfies(environment -> assertThat(environment.id()).isEqualTo("default"));
        assertThat(repository.findById("broken")).isEmpty();
    }
}
