package dev.orbit.interfaces.rest;

import dev.orbit.application.usecase.EnvironmentPersistenceException;
import dev.orbit.domain.model.Environment;
import dev.orbit.domain.port.EnvironmentRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/environments")
public class EnvironmentController {

    private final EnvironmentRepository environmentRepository;

    public EnvironmentController(EnvironmentRepository environmentRepository) {
        this.environmentRepository = environmentRepository;
    }

    @GetMapping
    public List<Environment> findAll() {
        try {
            return environmentRepository.findAll();
        } catch (IOException exception) {
            throw new EnvironmentPersistenceException("Unable to list environments.", exception);
        }
    }

    @PostMapping
    public Environment save(@RequestBody Environment environment) {
        try {
            return environmentRepository.save(environment);
        } catch (IOException exception) {
            throw new EnvironmentPersistenceException("Unable to save environment.", exception);
        }
    }
}
