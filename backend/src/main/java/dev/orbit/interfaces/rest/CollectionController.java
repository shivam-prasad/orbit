package dev.orbit.interfaces.rest;

import dev.orbit.application.usecase.CollectionPersistenceException;
import dev.orbit.application.usecase.SaveCollectionUseCase;
import dev.orbit.domain.model.RequestCollection;
import dev.orbit.domain.port.CollectionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/collections")
public class CollectionController {

    private final CollectionRepository collectionRepository;
    private final SaveCollectionUseCase saveCollectionUseCase;

    public CollectionController(CollectionRepository collectionRepository, SaveCollectionUseCase saveCollectionUseCase) {
        this.collectionRepository = collectionRepository;
        this.saveCollectionUseCase = saveCollectionUseCase;
    }

    @GetMapping
    public List<RequestCollection> findAll() {
        try {
            return collectionRepository.findAll();
        } catch (IOException exception) {
            throw new CollectionPersistenceException("Unable to list collections.", exception);
        }
    }

    @GetMapping("/{id}")
    public RequestCollection findById(@PathVariable String id) {
        try {
            return collectionRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Collection not found."));
        } catch (IOException exception) {
            throw new CollectionPersistenceException("Unable to read collection.", exception);
        }
    }

    @PostMapping
    public RequestCollection save(@RequestBody RequestCollection collection) {
        return saveCollectionUseCase.save(collection);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        try {
            collectionRepository.deleteById(id);
        } catch (IOException exception) {
            throw new CollectionPersistenceException("Unable to delete collection.", exception);
        }
    }
}
