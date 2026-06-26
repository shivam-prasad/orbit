package dev.orbit.application.usecase;

public class RequestHistoryPersistenceException extends RuntimeException {

    public RequestHistoryPersistenceException(String message, Throwable cause) {
        super(message, cause);
    }
}
