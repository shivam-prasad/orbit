package dev.orbit.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.orbit.application.service.EnvironmentVariableResolver;
import dev.orbit.application.service.RequestPreparationService;
import dev.orbit.application.usecase.ExecuteRequestUseCase;
import dev.orbit.application.usecase.SaveCollectionUseCase;
import dev.orbit.domain.port.CollectionRepository;
import dev.orbit.domain.port.EnvironmentRepository;
import dev.orbit.domain.port.HttpTransport;
import dev.orbit.domain.port.IdGenerator;
import dev.orbit.domain.port.RequestHistoryRepository;
import dev.orbit.infrastructure.curl.CurlCommandExporter;
import dev.orbit.infrastructure.curl.CurlCommandParser;
import dev.orbit.infrastructure.filesystem.FileSystemCollectionRepository;
import dev.orbit.infrastructure.filesystem.FileSystemEnvironmentRepository;
import dev.orbit.infrastructure.filesystem.FileSystemRequestHistoryRepository;
import dev.orbit.infrastructure.http.JdkHttpTransport;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.net.http.HttpClient;
import java.time.Clock;

@Configuration(proxyBeanMethods = false)
public class ApplicationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    IdGenerator idGenerator() {
        return new UuidIdGenerator();
    }

    @Bean
    HttpClient httpClient(OrbitProperties properties) {
        return HttpClient.newBuilder()
                .connectTimeout(properties.getConnectTimeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Bean
    HttpTransport httpTransport(HttpClient httpClient, OrbitProperties properties) {
        return new JdkHttpTransport(httpClient, properties.getRequestTimeout());
    }

    @Bean
    CollectionRepository collectionRepository(OrbitProperties properties, ObjectMapper objectMapper) {
        return new FileSystemCollectionRepository(properties.getStorageRoot(), objectMapper);
    }

    @Bean
    EnvironmentRepository environmentRepository(OrbitProperties properties, ObjectMapper objectMapper) {
        return new FileSystemEnvironmentRepository(properties.getStorageRoot(), objectMapper);
    }

    @Bean
    RequestHistoryRepository requestHistoryRepository(OrbitProperties properties, ObjectMapper objectMapper) {
        return new FileSystemRequestHistoryRepository(properties.getStorageRoot(), objectMapper);
    }

    @Bean
    EnvironmentVariableResolver environmentVariableResolver() {
        return new EnvironmentVariableResolver();
    }

    @Bean
    RequestPreparationService requestPreparationService(EnvironmentVariableResolver variableResolver) {
        return new RequestPreparationService(variableResolver);
    }

    @Bean
    ExecuteRequestUseCase executeRequestUseCase(
            RequestPreparationService preparationService,
            HttpTransport transport,
            RequestHistoryRepository historyRepository,
            IdGenerator idGenerator,
            Clock clock
    ) {
        return new ExecuteRequestUseCase(preparationService, transport, historyRepository, idGenerator, clock);
    }

    @Bean
    SaveCollectionUseCase saveCollectionUseCase(CollectionRepository repository, IdGenerator idGenerator, Clock clock) {
        return new SaveCollectionUseCase(repository, idGenerator, clock);
    }

    @Bean
    CurlCommandParser curlCommandParser(IdGenerator idGenerator) {
        return new CurlCommandParser(idGenerator);
    }

    @Bean
    CurlCommandExporter curlCommandExporter() {
        return new CurlCommandExporter();
    }

    @Bean
    WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                        .allowedOrigins(
                                "http://localhost:1420",
                                "http://127.0.0.1:1420",
                                "http://localhost:5173",
                                "http://127.0.0.1:5173",
                                "http://tauri.localhost",
                                "tauri://localhost"
                        )
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        .allowedHeaders("*");
            }
        };
    }
}
