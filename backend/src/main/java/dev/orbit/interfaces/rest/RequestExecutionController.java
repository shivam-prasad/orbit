package dev.orbit.interfaces.rest;

import dev.orbit.application.usecase.ExecuteRequestCommand;
import dev.orbit.application.usecase.ExecuteRequestUseCase;
import dev.orbit.domain.model.ApiRequest;
import dev.orbit.domain.model.RequestExecutionResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/requests")
public class RequestExecutionController {

    private final ExecuteRequestUseCase executeRequestUseCase;

    public RequestExecutionController(ExecuteRequestUseCase executeRequestUseCase) {
        this.executeRequestUseCase = executeRequestUseCase;
    }

    @PostMapping("/execute")
    public RequestExecutionResult execute(@RequestBody ExecuteRequestHttpRequest request) {
        return executeRequestUseCase.execute(new ExecuteRequestCommand(
                request.request(),
                request.environment(),
                request.shouldSaveToHistory()
        ));
    }

    public record ExecuteRequestHttpRequest(ApiRequest request, Map<String, String> environment, Boolean saveToHistory) {

        boolean shouldSaveToHistory() {
            return saveToHistory == null || saveToHistory;
        }
    }
}
