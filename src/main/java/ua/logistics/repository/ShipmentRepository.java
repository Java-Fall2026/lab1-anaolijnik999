package ua.logistics.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.model.CargoType;
import ua.logistics.model.Shipment;
import ua.logistics.model.ShipmentStatus;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

/**
 * Repository of {@link Shipment}s identified by their tracking number.
 * <p>
 * All domain logic lives here: the generic storage is inherited from {@link GenericRepository}
 * and is reached only through its public methods.
 */
public class ShipmentRepository extends GenericRepository<Shipment> {

    private static final Logger log = LoggerFactory.getLogger(ShipmentRepository.class);

    /** Lightest first; the tracking number breaks ties so the result is deterministic. */
    private static final Comparator<Shipment> BY_WEIGHT_ASCENDING = Comparator
            .comparingDouble(Shipment::getCargoWeightKg)
            .thenComparing(Shipment::getTrackingNumber);

    /** Oldest first; the tracking number breaks ties so the result is deterministic. */
    private static final Comparator<Shipment> BY_CREATION_DATE = Comparator
            .comparing(Shipment::getCreationDate)
            .thenComparing(Shipment::getTrackingNumber);

    public ShipmentRepository() {
        super("shipments", Shipment::getTrackingNumber);
    }

    // ------------------------------------------------------------------ sorting

    /**
     * Sorts by cargo weight, lightest first.
     */
    public List<Shipment> sortByWeightAscending() {
        return findAllSorted("cargo weight ASC, tracking number ASC", BY_WEIGHT_ASCENDING);
    }

    /**
     * Multi-level sort: status in lifecycle order (the order of the enum constants), then
     * creation date newest first, then tracking number.
     */
    public List<Shipment> sortByStatusThenCreationDateDescending() {
        Comparator<Shipment> comparator = Comparator
                .comparing(Shipment::getStatus)
                .thenComparing(Comparator.comparing(Shipment::getCreationDate).reversed())
                .thenComparing(Shipment::getTrackingNumber);
        return findAllSorted("status ASC, creation date DESC, tracking number ASC", comparator);
    }

    // ------------------------------------------------------------------ search

    /**
     * Partial, case-insensitive match on the tracking number.
     *
     * @param fragment text that the tracking number must contain; an empty fragment matches all
     * @return matching shipments ordered by tracking number
     */
    public List<Shipment> findByTrackingNumberContaining(String fragment) {
        Objects.requireNonNull(fragment, "Tracking number fragment must not be null");
        String needle = fragment.toLowerCase(Locale.ROOT);
        List<Shipment> found = stream()
                .filter(shipment -> shipment.getTrackingNumber().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(Comparator.comparing(Shipment::getTrackingNumber))
                .toList();
        logSearchResult("tracking number contains '" + fragment + "'", found.size());
        return found;
    }

    /**
     * Range search on the creation date; both bounds are inclusive.
     *
     * @return shipments created between {@code from} and {@code to}, oldest first
     * @throws IllegalArgumentException if {@code from} is after {@code to}
     */
    public List<Shipment> findByCreationDateBetween(LocalDate from, LocalDate to) {
        Objects.requireNonNull(from, "Start date must not be null");
        Objects.requireNonNull(to, "End date must not be null");
        if (from.isAfter(to)) {
            throw invalidArgument("Start date " + from + " is after end date " + to);
        }
        List<Shipment> found = stream()
                .filter(shipment -> !shipment.getCreationDate().isBefore(from))
                .filter(shipment -> !shipment.getCreationDate().isAfter(to))
                .sorted(BY_CREATION_DATE)
                .toList();
        logSearchResult("creation date in [" + from + ", " + to + "]", found.size());
        return found;
    }

    /**
     * Two conditions at once: the cargo type equals the given one AND the cargo weight is at
     * least {@code minKg}.
     *
     * @return matching shipments, lightest first
     */
    public List<Shipment> findByCargoTypeAndMinWeight(CargoType cargoType, double minKg) {
        Objects.requireNonNull(cargoType, "Cargo type must not be null");
        List<Shipment> found = stream()
                .filter(shipment -> shipment.getCargoType() == cargoType)
                .filter(shipment -> shipment.getCargoWeightKg() >= minKg)
                .sorted(BY_WEIGHT_ASCENDING)
                .toList();
        logSearchResult("cargo type is " + cargoType + " and weight >= " + minKg, found.size());
        return found;
    }

    /**
     * Finds one shipment that currently has the given status.
     *
     * @return the first such shipment in insertion order, or an empty {@link Optional}
     */
    public Optional<Shipment> findFirstByStatus(ShipmentStatus status) {
        Objects.requireNonNull(status, "Status must not be null");
        Optional<Shipment> found = stream()
                .filter(shipment -> shipment.getStatus() == status)
                .findFirst();
        logSearchResult("status is " + status + " (first match)", found);
        return found;
    }

    /**
     * Lists the name of each sender company once, in alphabetical order (ignoring case).
     */
    public List<String> findDistinctSenderNames() {
        List<String> names = stream()
                .map(shipment -> shipment.getSender().companyName())
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        logSearchResult("distinct sender names", names.size());
        return names;
    }

    /**
     * Returns the {@code count} shipments with the largest cargo weight, heaviest first.
     *
     * @param count how many shipments to return; zero gives an empty list
     * @throws IllegalArgumentException if {@code count} is negative
     */
    public List<Shipment> findHeaviest(int count) {
        if (count < 0) {
            throw invalidArgument("Count must not be negative, got: " + count);
        }
        List<Shipment> heaviest = stream()
                .sorted(Comparator.comparingDouble(Shipment::getCargoWeightKg).reversed()
                        .thenComparing(Shipment::getTrackingNumber))
                .limit(count)
                .toList();
        logSearchResult("top " + count + " by cargo weight", heaviest.size());
        return heaviest;
    }

    // ------------------------------------------------------------------ grouping and aggregation

    /**
     * Counts shipments per status. Statuses without shipments are absent from the result.
     *
     * @return status to number of shipments, in the order of the enum constants
     */
    public Map<ShipmentStatus, Long> countByStatus() {
        Map<ShipmentStatus, Long> counts = stream()
                .collect(Collectors.groupingBy(
                        Shipment::getStatus,
                        () -> new EnumMap<>(ShipmentStatus.class),
                        Collectors.counting()));
        log.info("Counted {} shipment(s) in {} status group(s)", size(), counts.size());
        return counts;
    }

    /**
     * Averages the cargo weight per cargo type. Types without shipments are absent from the result.
     *
     * @return cargo type to average weight in kilograms, in the order of the enum constants
     */
    public Map<CargoType, Double> averageWeightByCargoType() {
        Map<CargoType, Double> averages = stream()
                .collect(Collectors.groupingBy(
                        Shipment::getCargoType,
                        () -> new EnumMap<>(CargoType.class),
                        Collectors.averagingDouble(Shipment::getCargoWeightKg)));
        log.info("Averaged cargo weight over {} cargo type group(s)", averages.size());
        return averages;
    }

    /**
     * Finds the largest cargo weight among all shipments.
     *
     * @return the maximum in kilograms, or an empty {@link OptionalDouble} for an empty repository
     */
    public OptionalDouble findMaxCargoWeightKg() {
        OptionalDouble max = stream()
                .mapToDouble(Shipment::getCargoWeightKg)
                .max();
        log.info("Maximum cargo weight among {} shipment(s): {}", size(), max);
        return max;
    }
}
