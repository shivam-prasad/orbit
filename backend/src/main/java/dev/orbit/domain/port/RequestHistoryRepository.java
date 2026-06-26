package dev.orbit.domain.port;

import dev.orbit.domain.model.RequestHistoryEntry;

import java.io.IOException;
import java.util.List;

public interface RequestHistoryRepository {

    List<RequestHistoryEntry> findRecent() throws IOException;

    void record(RequestHistoryEntry entry) throws IOException;

    void clear() throws IOException;
}
