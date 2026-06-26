package dev.orbit.interfaces.rest;

import dev.orbit.application.usecase.ExecuteRequestCommand;
import dev.orbit.application.usecase.ExecuteRequestUseCase;
import dev.orbit.application.usecase.EnvironmentPersistenceException;
import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.port.EnvironmentRepository;
import dev.orbit.domain.model.RequestExecutionResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/requests")
public class RequestExecutionController {

    private final ExecuteRequestUseCase executeRequestUseCase;
    private final EnvironmentRepository environmentRepository;

    public RequestExecutionController(ExecuteRequestUseCase executeRequestUseCase, EnvironmentRepository environmentRepository) {
        this.executeRequestUseCase = executeRequestUseCase;
        this.environmentRepository = environmentRepository;
    }

    @PostMapping("/execute")
    public RequestExecutionResult execute(@RequestBody ExecuteRequestHttpRequest request) {
        return executeRequestUseCase.execute(new ExecuteRequestCommand(
                request.request(),
                resolveVariables(request),
                request.shouldSaveToHistory()
        ));
    }

    private Map<String, String> resolveVariables(ExecuteRequestHttpRequest request) {
        if (request.environment() != null && !request.environment().isEmpty()) {
            return request.environment();
        }

        if (request.environmentId() == null || request.environmentId().isBlank()) {
            return Map.of();
        }

        try {
            return environmentRepository.findById(request.environmentId())
                    .map(dev.orbit.domain.model.Environment::variables)
                    .orElse(Map.of());
        } catch (IOException exception) {
            throw new EnvironmentPersistenceException("Unable to read environment.", exception);
        }
    }

    public record ExecuteRequestHttpRequest(
            ApiRequest request,
            Map<String, String> environment,
            String environmentId,
            Boolean saveToHistory
    ) {

        boolean shouldSaveToHistory() {
            return saveToHistory == null || saveToHistory;
        }
    }
}
