package ua.logistics.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.exception.DuplicateIdentityException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public class GenericRepository<T> {

    private static final Logger log = LoggerFactory.getLogger(GenericRepository.class);

    private final String name;
    private final IdentityExtractor<T> idExtractor;
    private final Map<String, T> items = new LinkedHashMap<>();

    public GenericRepository(String name, IdentityExtractor<T> idExtractor) {
        this.name = Objects.requireNonNull(name, "Repository name must not be null");
        this.idExtractor = Objects.requireNonNull(idExtractor, "Identity extractor must not be null");
    }

    public String getName() {
        return name;
    }

    public void add(T item) {
        String id = extractAndValidateId(item);
        if (items.containsKey(id)) {
            log.error("Failed to add duplicate identity '{}' to repository '{}'", id, name);
            throw new DuplicateIdentityException("Duplicate identity '" + id + "' in repository '" + name + "'");
        }
        items.put(id, item);
        log.info("Added entity with identity '{}' to repository '{}'", id, name);
    }

    public boolean addIfAbsent(T item) {
        String id = extractAndValidateId(item);
        if (items.containsKey(id)) {
            log.warn("Skipped duplicate identity '{}' in repository '{}'", id, name);
            return false;
        }
        items.put(id, item);
        log.info("Added entity with identity '{}' to repository '{}'", id, name);
        return true;
    }

    public Optional<T> findByIdentity(String id) {
        if (id == null || id.isBlank()) {
            log.warn("Requested lookup with blank or null identity in repository '{}'", name);
            return Optional.empty();
        }
        T found = items.get(id);
        if (found == null) {
            log.warn("Entity with identity '{}' not found in repository '{}'", id, name);
            return Optional.empty();
        }
        return Optional.of(found);
    }

    public boolean removeByIdentity(String id) {
        if (id == null || id.isBlank()) {
            log.warn("Requested removal with blank or null identity in repository '{}'", name);
            return false;
        }
        T removed = items.remove(id);
        if (removed == null) {
            log.warn("Entity with identity '{}' not found for removal in repository '{}'", id, name);
            return false;
        }
        log.info("Removed entity with identity '{}' from repository '{}'", id, name);
        return true;
    }

    public List<T> findAll() {
        return new ArrayList<>(items.values());
    }

    public int size() {
        return items.size();
    }

    private String extractAndValidateId(T item) {
        Objects.requireNonNull(item, "Entity must not be null");
        String id = idExtractor.extract(item);
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Extracted identity must not be null or blank");
        }
        return id;
    }
}