package dev.orbit.interfaces.rest;

import dev.orbit.application.usecase.RequestHistoryPersistenceException;
import dev.orbit.domain.model.RequestHistoryEntry;
import dev.orbit.domain.port.RequestHistoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/history")
public class RequestHistoryController {

    private final RequestHistoryRepository historyRepository;

    public RequestHistoryController(RequestHistoryRepository historyRepository) {
        this.historyRepository = historyRepository;
    }

    @GetMapping
    public List<RequestHistoryEntry> findRecent() {
        try {
            return historyRepository.findRecent();
        } catch (IOException exception) {
            throw new RequestHistoryPersistenceException("Unable to list request history.", exception);
        }
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear() {
        try {
            historyRepository.clear();
        } catch (IOException exception) {
            throw new RequestHistoryPersistenceException("Unable to clear request history.", exception);
        }
    }
}
