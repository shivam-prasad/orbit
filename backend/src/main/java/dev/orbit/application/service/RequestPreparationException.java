package dev.orbit.application.service;

public class RequestPreparationException extends RuntimeException {

    public RequestPreparationException(String message) {
        super(message);
    }

    public RequestPreparationException(String message, Throwable cause) {
        super(message, cause);
    }
}
