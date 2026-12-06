package ua.logistics.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.exception.DuplicateIdentityException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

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

    /**
     * Returns a lazy stream over the live contents of this repository.
     * <p>
     * Unlike {@link #findAll()}, which eagerly copies the items into an independent list,
     * this method copies nothing: the stream reads the repository's own data when a terminal
     * operation runs. It can be consumed only once, and the repository must not be modified
     * while the stream is being traversed (a {@link java.util.ConcurrentModificationException}
     * is the usual result).
     * The stream cannot add or remove items, but the items themselves are the stored
     * objects, exactly as in {@link #findAll()}.
     *
     * @return a new sequential stream over the stored items in insertion order
     */
    public Stream<T> stream() {
        return items.values().stream();
    }

    public int size() {
        return items.size();
    }

    /**
     * Returns all items ordered by the given comparator.
     * <p>
     * The sort is stable: items that the comparator considers equal keep their insertion order.
     *
     * @param comparator the order to apply; must not be {@code null}
     * @return a new unmodifiable list; the repository is not changed
     */
    public List<T> findAllSorted(Comparator<T> comparator) {
        return findAllSorted("custom comparator", comparator);
    }

    /**
     * Same as {@link #findAllSorted(Comparator)}, but lets a subclass name the sort criterion,
     * so that the single log entry written here says what the items were sorted by.
     *
     * @param criterion  human-readable description of the order, used for logging
     * @param comparator the order to apply; must not be {@code null}
     * @return a new unmodifiable list; the repository is not changed
     */
    protected List<T> findAllSorted(String criterion, Comparator<T> comparator) {
        Objects.requireNonNull(criterion, "Sort criterion must not be null");
        Objects.requireNonNull(comparator, "Comparator must not be null");
        List<T> sorted = items.values().stream()
                .sorted(comparator)
                .toList();
        logSorted(criterion, sorted.size());
        return sorted;
    }

    /**
     * Returns all items ordered by the identity keys that this repository already stores.
     * <p>
     * Keys are compared with {@link String#compareTo(String)}. {@link SortOrder#ASC} uses that
     * order as is, {@link SortOrder#DESC} uses its reverse.
     *
     * @param order the direction of the sort; must not be {@code null}
     * @return a new unmodifiable list; the repository is not changed
     */
    public List<T> findAllSortedByIdentity(SortOrder order) {
        Objects.requireNonNull(order, "Sort order must not be null");
        Comparator<Map.Entry<String, T>> byKey = Map.Entry.comparingByKey();
        Comparator<Map.Entry<String, T>> ordered = switch (order) {
            case ASC -> byKey;
            case DESC -> byKey.reversed();
        };
        List<T> sorted = items.entrySet().stream()
                .sorted(ordered)
                .map(Map.Entry::getValue)
                .toList();
        logSorted("identity " + order, sorted.size());
        return sorted;
    }

    /**
     * Logs the outcome of a search: INFO when something was found, WARN when nothing was.
     *
     * @param criterion human-readable description of the search condition
     * @param found     number of items found
     */
    protected final void logSearchResult(String criterion, int found) {
        if (found == 0) {
            log.warn("Search in repository '{}' by [{}] found nothing", name, criterion);
        } else {
            log.info("Search in repository '{}' by [{}] found {} item(s)", name, criterion, found);
        }
    }

    /**
     * Logs the outcome of a search that returns at most one item.
     *
     * @param criterion human-readable description of the search condition
     * @param found     the search result
     */
    protected final void logSearchResult(String criterion, Optional<?> found) {
        logSearchResult(criterion, found.map(item -> 1).orElse(0));
    }

    /**
     * Logs the rejected argument at ERROR level and returns the exception to throw, so the
     * event is logged once, in the place where the exception is created.
     *
     * @param message the exception message
     * @return an {@link IllegalArgumentException} for the caller to throw
     */
    protected final IllegalArgumentException invalidArgument(String message) {
        log.error("Rejected argument in repository '{}': {}", name, message);
        return new IllegalArgumentException(message);
    }

    private void logSorted(String criterion, int returned) {
        log.info("Sorted repository '{}' by [{}], returned {} item(s)", name, criterion, returned);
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