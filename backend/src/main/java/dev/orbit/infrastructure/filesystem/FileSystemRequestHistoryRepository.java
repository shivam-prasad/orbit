package dev.orbit.infrastructure.filesystem;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import dev.orbit.domain.model.RequestHistoryEntry;
import dev.orbit.domain.port.RequestHistoryRepository;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class FileSystemRequestHistoryRepository implements RequestHistoryRepository {

    public static final int HISTORY_LIMIT = 50;

    private static final String HISTORY_DIRECTORY = "history";
    private static final String HISTORY_FILE = "requests.json";
    private static final TypeReference<List<RequestHistoryEntry>> HISTORY_TYPE = new TypeReference<>() {
    };

    private final Path historyFile;
    private final ObjectMapper objectMapper;

    public FileSystemRequestHistoryRepository(Path storageRoot, ObjectMapper objectMapper) {
        this.historyFile = storageRoot.resolve(HISTORY_DIRECTORY).resolve(HISTORY_FILE);
        this.objectMapper = objectMapper.copy()
                .findAndRegisterModules()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    @Override
    public List<RequestHistoryEntry> findRecent() {
        return readSafely();
    }

    @Override
    public void record(RequestHistoryEntry entry) throws IOException {
        List<RequestHistoryEntry> nextEntries = new ArrayList<>();
        nextEntries.add(entry);
        nextEntries.addAll(readSafely().stream()
                .limit(HISTORY_LIMIT - 1L)
                .toList());

        write(List.copyOf(nextEntries));
    }

    @Override
    public void clear() throws IOException {
        Files.deleteIfExists(historyFile);
    }

    private List<RequestHistoryEntry> readSafely() {
        if (!Files.isRegularFile(historyFile)) {
            return List.of();
        }

        try {
            List<RequestHistoryEntry> entries = objectMapper.readValue(historyFile.toFile(), HISTORY_TYPE);
            return entries == null ? List.of() : List.copyOf(entries);
        } catch (IOException exception) {
            return List.of();
        }
    }

    private void write(List<RequestHistoryEntry> entries) throws IOException {
        Path parent = historyFile.getParent();
        Files.createDirectories(parent);
        Path temp = Files.createTempFile(parent, "requests-", ".tmp");
        objectMapper.writeValue(temp.toFile(), entries);
        moveAtomically(temp, historyFile);
    }

    private void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

}
