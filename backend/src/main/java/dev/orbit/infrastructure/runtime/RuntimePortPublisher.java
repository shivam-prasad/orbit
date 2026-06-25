package dev.orbit.infrastructure.runtime;

import dev.orbit.infrastructure.config.OrbitProperties;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

@Component
public class RuntimePortPublisher implements ApplicationListener<WebServerInitializedEvent> {

    private final OrbitProperties properties;

    public RuntimePortPublisher(OrbitProperties properties) {
        this.properties = properties;
    }

    @Override
    public void onApplicationEvent(WebServerInitializedEvent event) {
        Path runtimePortFile = properties.getRuntimePortFile();
        if (runtimePortFile == null) {
            return;
        }

        writePort(runtimePortFile, event.getWebServer().getPort());
    }

    private void writePort(Path runtimePortFile, int port) {
        try {
            Path parent = runtimePortFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }

            Path temporaryFile = runtimePortFile.resolveSibling(runtimePortFile.getFileName() + ".tmp");
            Files.writeString(temporaryFile, Integer.toString(port), StandardCharsets.UTF_8);
            moveAtomically(temporaryFile, runtimePortFile);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to publish runtime port.", exception);
        }
    }

    private void moveAtomically(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
