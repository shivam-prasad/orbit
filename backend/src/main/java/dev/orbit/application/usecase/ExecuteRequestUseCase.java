package dev.orbit.application.usecase;

import dev.orbit.application.service.RequestPreparationService;
import dev.orbit.domain.model.HttpResponseData;
import dev.orbit.domain.model.PreparedRequest;
import dev.orbit.domain.model.RequestHistoryEntry;
import dev.orbit.domain.model.RequestExecutionResult;
import dev.orbit.domain.port.HttpTransport;
import dev.orbit.domain.port.IdGenerator;
import dev.orbit.domain.port.RequestHistoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

public class ExecuteRequestUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExecuteRequestUseCase.class);

    private final RequestPreparationService preparationService;
    private final HttpTransport httpTransport;
    private final RequestHistoryRepository historyRepository;
    private final IdGenerator idGenerator;
    private final Clock clock;

    public ExecuteRequestUseCase(
            RequestPreparationService preparationService,
            HttpTransport httpTransport,
            RequestHistoryRepository historyRepository,
            IdGenerator idGenerator,
            Clock clock
    ) {
        this.preparationService = preparationService;
        this.httpTransport = httpTransport;
        this.historyRepository = historyRepository;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    public RequestExecutionResult execute(ExecuteRequestCommand command) {
        PreparedRequest preparedRequest = preparationService.prepare(command.request(), command.environment());
        long startedAt = System.nanoTime();

        try {
            HttpResponseData response = httpTransport.execute(preparedRequest);
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
            RequestExecutionResult result = new RequestExecutionResult(
                    preparedRequest.uri().toString(),
                    preparedRequest.method(),
                    response.statusCode(),
                    response.headers(),
                    response.body(),
                    elapsedMs,
                    response.sizeBytes()
            );
            if (command.saveToHistory()) {
                recordHistory(command, result);
            }
            return result;
        } catch (IOException exception) {
            throw new RequestExecutionException("Request failed: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new RequestExecutionException("Request was interrupted.", exception);
        }
    }

    private void recordHistory(ExecuteRequestCommand command, RequestExecutionResult result) {
        try {
            historyRepository.record(new RequestHistoryEntry(
                    idGenerator.newId("hist"),
                    command.request(),
                    Instant.now(clock),
                    result.statusCode()
            ));
        } catch (IOException exception) {
            LOGGER.warn("Unable to record request history.", exception);
        }
    }
}
