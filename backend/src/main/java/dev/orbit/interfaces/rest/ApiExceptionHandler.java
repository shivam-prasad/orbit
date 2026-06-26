package dev.orbit.interfaces.rest;

import dev.orbit.application.service.MissingVariableException;
import dev.orbit.application.service.RequestPreparationException;
import dev.orbit.application.usecase.CollectionPersistenceException;
import dev.orbit.application.usecase.EnvironmentPersistenceException;
import dev.orbit.application.usecase.RequestExecutionException;
import dev.orbit.application.usecase.RequestHistoryPersistenceException;
import dev.orbit.infrastructure.curl.CurlParseException;
import dev.orbit.infrastructure.filesystem.UnreadableCollectionException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler({MissingVariableException.class, RequestPreparationException.class, CurlParseException.class, IllegalArgumentException.class})
    public ResponseEntity<ApiError> badRequest(RuntimeException exception) {
        return ResponseEntity.badRequest().body(new ApiError("bad_request", exception.getMessage()));
    }

    @ExceptionHandler({RequestExecutionException.class})
    public ResponseEntity<ApiError> gatewayError(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ApiError("request_failed", exception.getMessage()));
    }

    @ExceptionHandler({CollectionPersistenceException.class, UnreadableCollectionException.class})
    public ResponseEntity<ApiError> storageError(RuntimeException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("storage_error", "Unable to access local collection storage."));
    }

    @ExceptionHandler(RequestHistoryPersistenceException.class)
    public ResponseEntity<ApiError> historyStorageError(RequestHistoryPersistenceException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("storage_error", "Unable to access local request history."));
    }

    @ExceptionHandler(EnvironmentPersistenceException.class)
    public ResponseEntity<ApiError> environmentStorageError(EnvironmentPersistenceException exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("storage_error", "Unable to access local environment storage."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadableRequest(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(new ApiError("invalid_json", "Request body is not valid JSON."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> responseStatus(ResponseStatusException exception) {
        String reason = exception.getReason() == null ? "Request failed." : exception.getReason();
        return ResponseEntity.status(exception.getStatusCode())
                .body(new ApiError("http_error", reason));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> unexpected(Exception exception) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiError("internal_error", "Unexpected server error."));
    }

    public record ApiError(String code, String message) {
    }
}
