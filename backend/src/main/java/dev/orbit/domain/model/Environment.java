package dev.orbit.domain.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Collections;

public record Environment(String id, String name, Map<String, String> variables) {

    public Environment {
        id = id == null ? "" : id;
        name = name == null ? "" : name;
        variables = variables == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(variables));
    }
}
