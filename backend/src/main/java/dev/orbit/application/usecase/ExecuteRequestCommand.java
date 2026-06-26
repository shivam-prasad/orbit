package dev.orbit.application.usecase;

import dev.orbit.domain.model.ApiRequest;

import java.util.Map;

public record ExecuteRequestCommand(ApiRequest request, Map<String, String> environment, boolean saveToHistory) {

    public ExecuteRequestCommand {
        environment = environment == null ? Map.of() : Map.copyOf(environment);
    }
}
