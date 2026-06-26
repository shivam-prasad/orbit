package dev.orbit.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;
import java.time.Duration;

@ConfigurationProperties(prefix = "orbit")
public class OrbitProperties {

    private Path storageRoot = Path.of(System.getProperty("user.home"), ".orbit");
    private Duration connectTimeout = Duration.ofSeconds(5);
    private Duration requestTimeout = Duration.ofSeconds(60);
    private Path runtimePortFile;
    private String sidecarAuthToken;

    public Path getStorageRoot() {
        return storageRoot;
    }

    public void setStorageRoot(Path storageRoot) {
        this.storageRoot = storageRoot;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }

    public Path getRuntimePortFile() {
        return runtimePortFile;
    }

    public void setRuntimePortFile(Path runtimePortFile) {
        this.runtimePortFile = runtimePortFile;
    }

    public String getSidecarAuthToken() {
        return sidecarAuthToken;
    }

    public void setSidecarAuthToken(String sidecarAuthToken) {
        this.sidecarAuthToken = sidecarAuthToken;
    }

    public boolean isSidecarAuthenticationEnabled() {
        return sidecarAuthToken != null && !sidecarAuthToken.isBlank();
    }
}
