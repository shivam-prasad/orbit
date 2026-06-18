package dev.orbit.application.usecase;

import dev.orbit.application.service.RequestPreparationService;
import dev.orbit.domain.model.HttpResponseData;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestExecutionResult;
import dev.orbit.domain.port.HttpTransport;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

public class ExecuteRequestUseCase {

    private final RequestPreparationService preparationService;
    private final HttpTransport httpTransport;

    public ExecuteRequestUseCase(RequestPreparationService preparationService, HttpTransport httpTransport) {
        this.preparationService = preparationService;
        this.httpTransport = httpTransport;
    }

    public RequestExecutionResult execute(ExecuteRequestCommand command) {
        PreparedRequest preparedRequest = preparationService.prepare(command.request(), command.environment());
        long startedAt = System.nanoTime();

        try {
            HttpResponseData response = httpTransport.execute(preparedRequest);
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            return new RequestExecutionResult(
                    preparedRequest.uri().toString(),
                    preparedRequest.method(),
                    response.statusCode(),
                    response.headers(),
                    response.body(),
                    elapsedMs,
                    response.sizeBytes()
            );
        } catch (IOException exception) {
            throw new RequestExecutionException("Request failed: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RequestExecutionException("Request was interrupted.", exception);
        }
    }
}
