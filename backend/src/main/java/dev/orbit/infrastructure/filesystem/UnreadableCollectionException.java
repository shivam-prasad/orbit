package dev.orbit.infrastructure.filesystem;

import java.nio.file.Path;

public class UnreadableCollectionException extends RuntimeException {

    public UnreadableCollectionException(Path path, Throwable cause) {
        super("Unable to read collection file: " + path, cause);
    }
}
