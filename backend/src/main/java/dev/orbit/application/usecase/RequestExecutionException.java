package dev.orbit.application.usecase;

public class RequestExecutionException extends RuntimeException {

    public RequestExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
