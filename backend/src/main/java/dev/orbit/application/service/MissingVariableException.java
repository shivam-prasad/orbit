package dev.orbit.application.service;

import java.util.List;

public class MissingVariableException extends RuntimeException {

    private final List<String> variableNames;

    public MissingVariableException(List<String> variableNames) {
        super("Missing environment variable(s): " + String.join(", ", variableNames));
        this.variableNames = List.copyOf(variableNames);
    }

    public List<String> variableNames() {
        return variableNames;
    }
}
