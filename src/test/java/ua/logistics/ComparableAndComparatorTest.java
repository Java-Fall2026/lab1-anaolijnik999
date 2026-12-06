package ua.logistics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.logistics.model.CargoType;
import ua.logistics.model.Client;
import ua.logistics.model.Shipment;
import ua.logistics.model.ShipmentStatus;
import ua.logistics.model.Vehicle;
import ua.logistics.repository.ShipmentRepository;
import ua.logistics.repository.SortOrder;
import ua.logistics.repository.VehicleRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComparableAndComparatorTest {

    private static final Client CLIENT = new Client("12345678", "Test Client", "+380500000000");
    private static final LocalDate DAY = LocalDate.of(2025, 10, 1);

    private static Shipment shipment(String tracking, double weightKg, LocalDate date, ShipmentStatus status) {
        return new Shipment(tracking, CLIENT, CargoType.STANDARD, weightKg, date, status);
    }

    private static List<String> vins(List<Vehicle> vehicles) {
        return vehicles.stream().map(Vehicle::vinCode).toList();
    }

    private static List<String> trackingNumbers(List<Shipment> shipments) {
        return shipments.stream().map(Shipment::getTrackingNumber).toList();
    }

    @Test
    @DisplayName("Collections.sort orders vehicles by max weight (natural order)")
    void naturalOrderOfVehicles() {
        List<Vehicle> vehicles = new ArrayList<>(List.of(
                new Vehicle("VIN-C", "Volvo FH", 20000.0),
                new Vehicle("VIN-A", "MAN TGX", 10000.0),
                new Vehicle("VIN-B", "Scania R450", 15000.0)));

        Collections.sort(vehicles);

        assertEquals(List.of("VIN-A", "VIN-B", "VIN-C"), vins(vehicles));
    }

    @Test
    @DisplayName("Vehicle natural order breaks weight ties by VIN, then by model")
    void vehicleNaturalOrderTieBreakers() {
        List<Vehicle> vehicles = new ArrayList<>(List.of(
                new Vehicle("VIN-2", "B model", 10000.0),
                new Vehicle("VIN-1", "Z model", 10000.0),
                new Vehicle("VIN-1", "A model", 10000.0)));

        Collections.sort(vehicles);

        assertEquals(List.of("A model", "Z model", "B model"), vehicles.stream().map(Vehicle::model).toList());
    }

    @Test
    @DisplayName("Collections.sort orders shipments by tracking number (natural order)")
    void naturalOrderOfShipments() {
        List<Shipment> shipments = new ArrayList<>(List.of(
                shipment("TRK-3", 10.0, DAY, ShipmentStatus.REGISTERED),
                shipment("TRK-1", 30.0, DAY, ShipmentStatus.REGISTERED),
                shipment("TRK-2", 20.0, DAY, ShipmentStatus.REGISTERED)));

        Collections.sort(shipments);

        assertEquals(List.of("TRK-1", "TRK-2", "TRK-3"), trackingNumbers(shipments));
    }

    @Test
    @DisplayName("compareTo is consistent with equals for vehicles and shipments")
    void compareToIsConsistentWithEquals() {
        Vehicle vehicle = new Vehicle("VIN-1", "MAN TGX", 10000.0);
        Vehicle sameVehicle = new Vehicle("VIN-1", "MAN TGX", 10000.0);
        Vehicle otherModel = new Vehicle("VIN-1", "Volvo FH", 10000.0);
        assertEquals(0, vehicle.compareTo(sameVehicle));
        assertEquals(vehicle, sameVehicle);
        assertNotEquals(0, vehicle.compareTo(otherModel));
        assertNotEquals(vehicle, otherModel);

        Shipment shipment = shipment("TRK-1", 10.0, DAY, ShipmentStatus.REGISTERED);
        Shipment sameTracking = shipment("TRK-1", 99.0, DAY.minusDays(5), ShipmentStatus.DELIVERED);
        Shipment otherTracking = shipment("TRK-2", 10.0, DAY, ShipmentStatus.REGISTERED);
        assertEquals(0, shipment.compareTo(sameTracking));
        assertEquals(shipment, sameTracking);
        assertNotEquals(0, shipment.compareTo(otherTracking));
        assertNotEquals(shipment, otherTracking);
    }

    @Test
    @DisplayName("Items whose weights differ by less than one are ordered correctly")
    void fractionalDifferenceBelowOne() {
        Vehicle lighter = new Vehicle("VIN-B", "MAN TGX", 100.2);
        Vehicle heavier = new Vehicle("VIN-A", "MAN TGX", 100.6);
        assertTrue(lighter.compareTo(heavier) < 0);
        assertTrue(heavier.compareTo(lighter) > 0);

        ShipmentRepository repo = new ShipmentRepository();
        repo.add(shipment("TRK-HEAVY", 100.6, DAY, ShipmentStatus.REGISTERED));
        repo.add(shipment("TRK-LIGHT", 100.2, DAY, ShipmentStatus.REGISTERED));

        assertEquals(List.of("TRK-LIGHT", "TRK-HEAVY"), trackingNumbers(repo.sortByWeightAscending()));
    }

    @Test
    @DisplayName("Multi-level vehicle comparator orders equal models by weight descending, ignoring case")
    void multiLevelVehicleComparator() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("V-1", "MAN TGX", 12000.0));
        repo.add(new Vehicle("V-2", "man tgx", 20000.0));
        repo.add(new Vehicle("V-3", "MAN TGX", 15000.0));
        repo.add(new Vehicle("V-4", "DAF XF", 5000.0));

        assertEquals(List.of("V-4", "V-2", "V-3", "V-1"), vins(repo.sortByModelThenMaxWeightDescending()));
    }

    @Test
    @DisplayName("Multi-level shipment comparator orders equal statuses by creation date, newest first")
    void multiLevelShipmentComparator() {
        ShipmentRepository repo = new ShipmentRepository();
        repo.add(shipment("TRK-1", 10.0, LocalDate.of(2025, 10, 1), ShipmentStatus.DELIVERED));
        repo.add(shipment("TRK-2", 10.0, LocalDate.of(2025, 10, 5), ShipmentStatus.REGISTERED));
        repo.add(shipment("TRK-3", 10.0, LocalDate.of(2025, 10, 9), ShipmentStatus.DELIVERED));
        repo.add(shipment("TRK-4", 10.0, LocalDate.of(2025, 10, 7), ShipmentStatus.REGISTERED));

        assertEquals(List.of("TRK-4", "TRK-2", "TRK-3", "TRK-1"),
                trackingNumbers(repo.sortByStatusThenCreationDateDescending()));
    }

    @Test
    @DisplayName("findAllSortedByIdentity gives mutually reversed lists for ASC and DESC")
    void sortByIdentityBothDirections() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("VIN-B", "MAN TGX", 10000.0));
        repo.add(new Vehicle("VIN-C", "Volvo FH", 12000.0));
        repo.add(new Vehicle("VIN-A", "Scania R450", 15000.0));

        List<Vehicle> ascending = repo.findAllSortedByIdentity(SortOrder.ASC);
        List<Vehicle> descending = repo.findAllSortedByIdentity(SortOrder.DESC);

        assertEquals(List.of("VIN-A", "VIN-B", "VIN-C"), vins(ascending));
        List<Vehicle> reversedAscending = new ArrayList<>(ascending);
        Collections.reverse(reversedAscending);
        assertEquals(reversedAscending, descending);
    }

    @Test
    @DisplayName("Sorting does not change the repository and rejects null arguments")
    void sortingLeavesRepositoryUntouchedAndRejectsNull() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("VIN-B", "MAN TGX", 20000.0));
        repo.add(new Vehicle("VIN-A", "Volvo FH", 10000.0));

        repo.findAllSorted(Comparator.naturalOrder());

        assertEquals(List.of("VIN-B", "VIN-A"), vins(repo.findAll()));
        assertThrows(NullPointerException.class, () -> repo.findAllSorted(null));
        assertThrows(NullPointerException.class, () -> repo.findAllSortedByIdentity(null));
    }

    @Test
    @DisplayName("TreeSet with a comparator inconsistent with equals keeps only one of two different vehicles")
    void treeSetWithInconsistentComparator() {
        Vehicle first = new Vehicle("VIN-1", "DAF XF", 19000.0);
        Vehicle second = new Vehicle("VIN-2", "Iveco S-Way", 19000.0);
        TreeSet<Vehicle> set = new TreeSet<>(Comparator.comparingDouble(Vehicle::maxWeightKg));

        assertNotEquals(first, second);
        assertTrue(set.add(first));
        assertFalse(set.add(second));

        assertEquals(1, set.size());
    }

    @Test
    @DisplayName("TreeSet with the natural order, which is consistent with equals, keeps both vehicles")
    void treeSetWithNaturalOrder() {
        TreeSet<Vehicle> set = new TreeSet<>();
        set.add(new Vehicle("VIN-1", "DAF XF", 19000.0));
        set.add(new Vehicle("VIN-2", "Iveco S-Way", 19000.0));

        assertEquals(2, set.size());
    }
}
