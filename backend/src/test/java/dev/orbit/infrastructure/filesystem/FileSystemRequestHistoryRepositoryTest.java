package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.HttpVerb;
import dev.orbit.domain.model.KeyValue;
import dev.orbit.domain.model.RequestBody;
import dev.orbit.domain.model.RequestHistoryEntry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FileSystemRequestHistoryRepositoryTest {

    @TempDir
    private Path storageRoot;

    private FileSystemRequestHistoryRepository repository;

    @BeforeEach
    void setUp() {
        repository = new FileSystemRequestHistoryRepository(storageRoot, new ObjectMapper());
    }

    @Test
    void missingHistoryReturnsEmptyList() {
        assertThat(repository.findRecent()).isEmpty();
    }

    @Test
    void recordsAndLoadsMostRecentRequestsFirst() throws Exception {
        repository.record(entry("hist_one", "First", "https://api.example.com/first", 200));
        repository.record(entry("hist_two", "Second", "https://api.example.com/second", 201));

        List<RequestHistoryEntry> entries = repository.findRecent();

        assertThat(entries).extracting(RequestHistoryEntry::id)
                .containsExactly("hist_two", "hist_one");
        assertThat(entries.get(0).request().name()).isEqualTo("Second");
        assertThat(entries.get(0).statusCode()).isEqualTo(201);
    }

    @Test
    void limitsHistoryToLatestFiftyRequests() throws Exception {
        for (int index = 0; index < 55; index++) {
            repository.record(entry("hist_" + index, "Request " + index, "https://api.example.com/" + index, 200));
        }

        List<RequestHistoryEntry> entries = repository.findRecent();

        assertThat(entries).hasSize(FileSystemRequestHistoryRepository.HISTORY_LIMIT);
        assertThat(entries.get(0).id()).isEqualTo("hist_54");
        assertThat(entries.get(49).id()).isEqualTo("hist_5");
    }

    @Test
    void clearRemovesHistory() throws Exception {
        repository.record(entry("hist_one", "First", "https://api.example.com/first", 200));

        repository.clear();

        assertThat(repository.findRecent()).isEmpty();
    }

    @Test
    void corruptHistoryFallsBackToEmptyAndCanBeOverwritten() throws Exception {
        Path historyFile = storageRoot.resolve("history").resolve("requests.json");
        Files.createDirectories(historyFile.getParent());
        Files.writeString(historyFile, "{not-json");

        assertThat(repository.findRecent()).isEmpty();

        repository.record(entry("hist_recovered", "Recovered", "https://api.example.com/recovered", 200));

        assertThat(repository.findRecent()).extracting(RequestHistoryEntry::id)
                .containsExactly("hist_recovered");
    }

    private RequestHistoryEntry entry(String id, String name, String url, int statusCode) {
        return new RequestHistoryEntry(
                id,
                new ApiRequest(
                        "req_" + id,
                        name,
                        HttpVerb.GET,
                        url,
                        List.of(KeyValue.enabled("Accept", "application/json")),
                        List.of(KeyValue.enabled("page", "1")),
                        RequestBody.none(),
                        "",
                        Instant.parse("2026-01-01T00:00:00Z"),
                        Instant.parse("2026-01-01T00:00:00Z")
                ),
                Instant.parse("2026-01-01T00:00:00Z"),
                statusCode
        );
    }
}
