package dev.orbit.domain.port;

import dev.orbit.domain.model.RequestCollection;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface CollectionRepository {

    List<RequestCollection> findAll() throws IOException;

    Optional<RequestCollection> findById(String id) throws IOException;

    RequestCollection save(RequestCollection collection) throws IOException;

    void deleteById(String id) throws IOException;
}
