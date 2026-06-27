package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.CollectionFolder;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;
import dev.orbit.domain.model.RequestCollection;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileSystemCollectionRepositoryTest {

    @TempDir
    private Path storageRoot;

    private FileSystemCollectionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new FileSystemCollectionRepository(storageRoot, new ObjectMapper());
    }

    @Test
    void savesCollection() throws Exception {
        RequestCollection collection = collection("col_one", "Collection One");

        repository.save(collection);

        Path file = storageRoot.resolve("collections").resolve("col_one").resolve("collection.json");
        assertThat(file).exists();
        assertThat(Files.readString(file)).contains("\"name\" : \"Collection One\"");
    }

    @Test
    void loadsCollectionById() throws Exception {
        repository.save(collection("col_one", "Collection One"));

        RequestCollection loaded = repository.findById("col_one").orElseThrow();

        assertThat(loaded.id()).isEqualTo("col_one");
        assertThat(loaded.name()).isEqualTo("Collection One");
        assertThat(loaded.folders()).extracting(CollectionFolder::name).containsExactly("Folder A");
        assertThat(loaded.requests()).extracting(ApiRequest::name).containsExactly("Request A");
        assertThat(loaded.requests().get(0).environmentId()).isEqualTo("local");
        assertThat(loaded.requests().get(0).saveToHistory()).isFalse();
    }

    @Test
    void overwritesExistingCollection() throws Exception {
        repository.save(collection("col_one", "First Name"));
        repository.save(collection("col_one", "Second Name"));

        List<RequestCollection> collections = repository.findAll();

        assertThat(collections).hasSize(1);
        assertThat(collections.get(0).name()).isEqualTo("Second Name");
    }

    @Test
    void missingCollectionReturnsEmpty() throws Exception {
        assertThat(repository.findById("missing")).isEmpty();
    }

    @Test
    void corruptCollectionFailsWithTypedExceptionWhenListing() throws Exception {
        Path corruptDirectory = storageRoot.resolve("collections").resolve("corrupt");
        Files.createDirectories(corruptDirectory);
        Files.writeString(corruptDirectory.resolve("collection.json"), "{not-json");

        assertThatThrownBy(() -> repository.findAll())
                .isInstanceOf(UnreadableCollectionException.class)
                .hasMessageContaining("Unable to read collection file");
    }

    @Test
    void corruptCollectionFailsWithTypedExceptionWhenLoadingById() throws Exception {
        Path corruptDirectory = storageRoot.resolve("collections").resolve("corrupt");
        Files.createDirectories(corruptDirectory);
        Files.writeString(corruptDirectory.resolve("collection.json"), "{not-json");

        assertThatThrownBy(() -> repository.findById("corrupt"))
                .isInstanceOf(UnreadableCollectionException.class)
                .hasMessageContaining("Unable to read collection file");
    }

    private RequestCollection collection(String id, String name) {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        return new RequestCollection(
                id,
                name,
                List.of(new CollectionFolder("fld_one", "Folder A", "", now, now)),
                List.of(new ApiRequest(
                        "req_one",
                        "Request A",
                        HttpVerb.GET,
                        "https://api.example.com/users",
                        List.of(KeyValue.enabled("Accept", "application/json")),
                        List.of(KeyValue.enabled("active", "true")),
                        RequestBody.none(),
                        "fld_one",
                        now,
                        now,
                        "local",
                        false
                )),
                now,
                now
        );
    }
}
