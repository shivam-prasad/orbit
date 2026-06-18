package dev.orbit.domain.port;

public interface IdGenerator {

    String newId(String prefix);
}
