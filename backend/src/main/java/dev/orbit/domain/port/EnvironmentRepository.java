package dev.orbit.domain.port;

import dev.orbit.domain.model.Environment;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

public interface EnvironmentRepository {

    List<Environment> findAll() throws IOException;

    Optional<Environment> findById(String id) throws IOException;

    Environment save(Environment environment) throws IOException;
}
