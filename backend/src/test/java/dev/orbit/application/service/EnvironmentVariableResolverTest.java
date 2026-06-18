package dev.orbit.application.service;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnvironmentVariableResolverTest {

    private final EnvironmentVariableResolver resolver = new EnvironmentVariableResolver();

    @Test
    void resolvesVariablesWithWhitespace() {
        String resolved = resolver.resolve("{{ baseUrl }}/users/{{userId}}", Map.of(
                "baseUrl", "https://api.example.com",
                "userId", "42"
        ));

        assertEquals("https://api.example.com/users/42", resolved);
    }

    @Test
    void failsWhenVariableIsMissing() {
        MissingVariableException exception = assertThrows(
                MissingVariableException.class,
                () -> resolver.resolve("Bearer {{token}}", Map.of())
        );

        assertEquals("Missing environment variable(s): token", exception.getMessage());
        assertEquals("token", exception.variableNames().get(0));
    }
}
