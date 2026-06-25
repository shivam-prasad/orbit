package dev.orbit.infrastructure.runtime;

import dev.orbit.infrastructure.config.OrbitProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.boot.web.context.WebServerInitializedEvent;
import org.springframework.boot.web.server.WebServer;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class RuntimePortPublisherTest {

    @TempDir
    private Path tempDir;

    @Test
    void writesSelectedServerPortWhenRuntimePortFileIsConfigured() throws Exception {
        Path portFile = tempDir.resolve("orbit-backend.port");
        OrbitProperties properties = new OrbitProperties();
        properties.setRuntimePortFile(portFile);

        new RuntimePortPublisher(properties).onApplicationEvent(new TestWebServerInitializedEvent(49152));

        assertThat(Files.readString(portFile)).isEqualTo("49152");
    }

    @Test
    void doesNothingWhenRuntimePortFileIsNotConfigured() {
        OrbitProperties properties = new OrbitProperties();

        new RuntimePortPublisher(properties).onApplicationEvent(new TestWebServerInitializedEvent(49152));

        assertThat(tempDir).isEmptyDirectory();
    }

    private static final class TestWebServerInitializedEvent extends WebServerInitializedEvent {

        private TestWebServerInitializedEvent(int port) {
            super(new TestWebServer(port));
        }

        @Override
        public WebServerApplicationContext getApplicationContext() {
            return null;
        }
    }

    private record TestWebServer(int port) implements WebServer {

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }

        @Override
        public int getPort() {
            return port;
        }
    }
}
