package dev.orbit.application.usecase;

public class EnvironmentPersistenceException extends RuntimeException {

    public EnvironmentPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
