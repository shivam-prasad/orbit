package dev.orbit.infrastructure.curl;

public class CurlParseException extends RuntimeException {

    public CurlParseException(String message) {
        super(message);
    }

    public CurlParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
