package ua.logistics.model;

import ua.logistics.util.LogisticsUtils;

import java.util.Comparator;

/**
 * A vehicle that can carry shipments.
 * <p>
 * Natural order: by maximum weight, then by VIN, then by model. All three record components
 * take part in the comparison because the record's generated {@code equals} uses all of them,
 * so {@code compareTo} returns 0 exactly when {@code equals} returns {@code true}.
 */
public record Vehicle(String vinCode, String model, double maxWeightKg) implements Comparable<Vehicle> {

    private static final Comparator<Vehicle> NATURAL_ORDER = Comparator
            .comparingDouble(Vehicle::maxWeightKg)
            .thenComparing(Vehicle::vinCode)
            .thenComparing(Vehicle::model);

    public Vehicle {
        LogisticsUtils.validateNotBlank(vinCode, "VIN code");
        LogisticsUtils.validateNotBlank(model, "Vehicle model");
        LogisticsUtils.validateStrictlyPositive(maxWeightKg, "Vehicle max weight");
    }

    /**
     * Compares by max weight, then VIN, then model. Never subtracts numbers, so fractional
     * differences and extreme values are ordered correctly.
     *
     * @throws NullPointerException if {@code other} is {@code null}
     */
    @Override
    public int compareTo(Vehicle other) {
        return NATURAL_ORDER.compare(this, other);
    }
}
