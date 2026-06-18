package dev.orbit.infrastructure.config;

import dev.orbit.domain.port.IdGenerator;

import java.util.UUID;

public class UuidIdGenerator implements IdGenerator {

    @Override
    public String newId(String prefix) {
        String normalizedPrefix = prefix == null || prefix.isBlank() ? "id" : prefix;
        return normalizedPrefix + "_" + UUID.randomUUID().toString().replace("-", "");
    }
}
