package ua.logistics.repository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.model.Vehicle;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Repository of {@link Vehicle}s identified by their VIN code.
 * <p>
 * All domain logic lives here: the generic storage is inherited from {@link GenericRepository}
 * and is reached only through its public methods.
 */
public class VehicleRepository extends GenericRepository<Vehicle> {

    private static final Logger log = LoggerFactory.getLogger(VehicleRepository.class);

    /** Case-insensitive model order; the VIN breaks ties so the result is deterministic. */
    private static final Comparator<Vehicle> BY_MODEL_THEN_VIN = Comparator
            .comparing(Vehicle::model, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(Vehicle::vinCode);

    public VehicleRepository() {
        super("vehicles", Vehicle::vinCode);
    }

    // ------------------------------------------------------------------ sorting

    /**
     * Sorts by maximum weight, heaviest first.
     */
    public List<Vehicle> sortByMaxWeightDescending() {
        Comparator<Vehicle> comparator = Comparator
                .comparingDouble(Vehicle::maxWeightKg).reversed()
                .thenComparing(Vehicle::vinCode);
        return findAllSorted("max weight DESC, VIN ASC", comparator);
    }

    /**
     * Multi-level sort: model A-Z (ignoring case), then maximum weight descending, then VIN.
     */
    public List<Vehicle> sortByModelThenMaxWeightDescending() {
        Comparator<Vehicle> comparator = Comparator
                .comparing(Vehicle::model, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Comparator.comparingDouble(Vehicle::maxWeightKg).reversed())
                .thenComparing(Vehicle::vinCode);
        return findAllSorted("model ASC, max weight DESC, VIN ASC", comparator);
    }

    // ------------------------------------------------------------------ search

    /**
     * Partial, case-insensitive match on the model name.
     *
     * @param fragment text that the model must contain; an empty fragment matches every vehicle
     * @return matching vehicles ordered by model, then VIN
     */
    public List<Vehicle> findByModelContaining(String fragment) {
        Objects.requireNonNull(fragment, "Model fragment must not be null");
        String needle = fragment.toLowerCase(Locale.ROOT);
        List<Vehicle> found = stream()
                .filter(vehicle -> vehicle.model().toLowerCase(Locale.ROOT).contains(needle))
                .sorted(BY_MODEL_THEN_VIN)
                .toList();
        logSearchResult("model contains '" + fragment + "'", found.size());
        return found;
    }

    /**
     * Range search on the maximum weight; both bounds are inclusive.
     *
     * @return vehicles with {@code minKg <= maxWeightKg <= maxKg} in natural order (lightest first)
     * @throws IllegalArgumentException if {@code minKg} is greater than {@code maxKg}
     */
    public List<Vehicle> findByMaxWeightBetween(double minKg, double maxKg) {
        if (minKg > maxKg) {
            throw invalidArgument("Minimum weight " + minKg + " is greater than maximum weight " + maxKg);
        }
        List<Vehicle> found = stream()
                .filter(vehicle -> vehicle.maxWeightKg() >= minKg)
                .filter(vehicle -> vehicle.maxWeightKg() <= maxKg)
                .sorted()
                .toList();
        logSearchResult("max weight in [" + minKg + ", " + maxKg + "]", found.size());
        return found;
    }

    /**
     * Two conditions at once: the model contains the fragment AND the maximum weight is at
     * least {@code minKg}.
     *
     * @return matching vehicles in natural order (lightest first)
     */
    public List<Vehicle> findByModelContainingAndMinWeight(String fragment, double minKg) {
        Objects.requireNonNull(fragment, "Model fragment must not be null");
        String needle = fragment.toLowerCase(Locale.ROOT);
        List<Vehicle> found = stream()
                .filter(vehicle -> vehicle.model().toLowerCase(Locale.ROOT).contains(needle))
                .filter(vehicle -> vehicle.maxWeightKg() >= minKg)
                .sorted()
                .toList();
        logSearchResult("model contains '" + fragment + "' and max weight >= " + minKg, found.size());
        return found;
    }

    /**
     * Finds one vehicle by exact model name (ignoring case).
     *
     * @return the first such vehicle in insertion order, or an empty {@link Optional}
     */
    public Optional<Vehicle> findFirstByModel(String model) {
        Objects.requireNonNull(model, "Model must not be null");
        Optional<Vehicle> found = stream()
                .filter(vehicle -> vehicle.model().equalsIgnoreCase(model))
                .findFirst();
        logSearchResult("model equals '" + model + "' (first match)", found);
        return found;
    }

    /**
     * Lists each model name once, in alphabetical order (ignoring case).
     */
    public List<String> findDistinctModels() {
        List<String> models = stream()
                .map(Vehicle::model)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        logSearchResult("distinct models", models.size());
        return models;
    }

    /**
     * Returns the {@code count} vehicles with the highest maximum weight, heaviest first.
     *
     * @param count how many vehicles to return; zero gives an empty list
     * @throws IllegalArgumentException if {@code count} is negative
     */
    public List<Vehicle> findTopByMaxWeight(int count) {
        if (count < 0) {
            throw invalidArgument("Count must not be negative, got: " + count);
        }
        List<Vehicle> top = stream()
                .sorted(Comparator.comparingDouble(Vehicle::maxWeightKg).reversed()
                        .thenComparing(Vehicle::vinCode))
                .limit(count)
                .toList();
        logSearchResult("top " + count + " by max weight", top.size());
        return top;
    }

    // ------------------------------------------------------------------ grouping and aggregation

    /**
     * Splits the vehicles into groups by model name. Groups are ordered by model name.
     *
     * @return model name to the vehicles of that model; empty for an empty repository
     */
    public Map<String, List<Vehicle>> groupByModel() {
        Map<String, List<Vehicle>> groups = stream()
                .collect(Collectors.groupingBy(Vehicle::model, TreeMap::new, Collectors.toList()));
        log.info("Grouped {} vehicle(s) by model into {} group(s)", size(), groups.size());
        return groups;
    }

    /**
     * Sums the maximum weight of all vehicles.
     *
     * @return the total in kilograms; {@code 0.0} for an empty repository
     */
    public double totalCapacityKg() {
        double total = stream()
                .mapToDouble(Vehicle::maxWeightKg)
                .reduce(0.0, Double::sum);
        log.info("Total capacity of {} vehicle(s) is {} kg", size(), total);
        return total;
    }
}
