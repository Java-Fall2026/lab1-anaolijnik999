package ua.logistics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.logistics.model.CargoType;
import ua.logistics.model.Client;
import ua.logistics.model.Shipment;
import ua.logistics.model.ShipmentStatus;
import ua.logistics.repository.ShipmentRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipmentRepositoryTest {

    private static final Client ALPHA = new Client("11111111", "Alpha Cargo", "+380501111111");
    private static final Client BETA = new Client("22222222", "beta Logistik", "+380502222222");

    private static Shipment shipment(String tracking, Client sender, CargoType type, double weightKg,
                                     LocalDate date, ShipmentStatus status) {
        return new Shipment(tracking, sender, type, weightKg, date, status);
    }

    private static List<String> trackingNumbers(List<Shipment> shipments) {
        return shipments.stream().map(Shipment::getTrackingNumber).toList();
    }

    private static ShipmentRepository sampleRepository() {
        ShipmentRepository repo = new ShipmentRepository();
        repo.add(shipment("TRK-001", ALPHA, CargoType.STANDARD, 1200.0, LocalDate.of(2025, 11, 3), ShipmentStatus.DELIVERED));
        repo.add(shipment("TRK-002", ALPHA, CargoType.FRAGILE, 350.5, LocalDate.of(2025, 11, 10), ShipmentStatus.IN_TRANSIT));
        repo.add(shipment("TRK-003", BETA, CargoType.FRAGILE, 800.0, LocalDate.of(2025, 11, 20), ShipmentStatus.REGISTERED));
        repo.add(shipment("EXP-004", BETA, CargoType.STANDARD, 2800.0, LocalDate.of(2025, 12, 1), ShipmentStatus.REGISTERED));
        return repo;
    }

    @Test
    @DisplayName("Tracking number search is partial and ignores case; no match gives an empty list")
    void searchByTrackingNumber() {
        ShipmentRepository repo = sampleRepository();

        assertEquals(List.of("TRK-001", "TRK-002", "TRK-003"), trackingNumbers(repo.findByTrackingNumberContaining("trk")));
        assertEquals(List.of("EXP-004"), trackingNumbers(repo.findByTrackingNumberContaining("exp")));
        assertTrue(repo.findByTrackingNumberContaining("ZZZ").isEmpty());
    }

    @Test
    @DisplayName("Date range search is inclusive and excludes dates outside the bounds")
    void searchByDateRange() {
        ShipmentRepository repo = sampleRepository();

        List<Shipment> found = repo.findByCreationDateBetween(LocalDate.of(2025, 11, 10), LocalDate.of(2025, 11, 20));

        assertEquals(List.of("TRK-002", "TRK-003"), trackingNumbers(found));
    }

    @Test
    @DisplayName("Date range search orders by date and validates its bounds")
    void searchByDateRangeOrderAndValidation() {
        ShipmentRepository repo = sampleRepository();
        LocalDate start = LocalDate.of(2025, 11, 1);
        LocalDate end = LocalDate.of(2025, 12, 31);

        assertEquals(List.of("TRK-001", "TRK-002", "TRK-003", "EXP-004"),
                trackingNumbers(repo.findByCreationDateBetween(start, end)));
        assertThrows(IllegalArgumentException.class, () -> repo.findByCreationDateBetween(end, start));
        assertThrows(NullPointerException.class, () -> repo.findByCreationDateBetween(null, end));
    }

    @Test
    @DisplayName("Two-condition search excludes shipments that satisfy only one condition")
    void searchByCargoTypeAndMinWeight() {
        ShipmentRepository repo = sampleRepository();

        // TRK-002 is FRAGILE but too light, EXP-004 is heavy enough but STANDARD.
        assertEquals(List.of("TRK-003"), trackingNumbers(repo.findByCargoTypeAndMinWeight(CargoType.FRAGILE, 500.0)));
        assertTrue(repo.findByCargoTypeAndMinWeight(CargoType.HAZARDOUS, 0.5).isEmpty());
    }

    @Test
    @DisplayName("Single-shipment search returns Optional.empty when nothing matches and sees status changes")
    void findFirstByStatus() {
        ShipmentRepository repo = sampleRepository();

        assertTrue(repo.findFirstByStatus(ShipmentStatus.RETURNED).isEmpty());
        assertEquals("TRK-003", repo.findFirstByStatus(ShipmentStatus.REGISTERED).map(Shipment::getTrackingNumber).orElse("none"));

        repo.findByIdentity("TRK-003").orElseThrow().setStatus(ShipmentStatus.RETURNED);
        assertEquals("TRK-003", repo.findFirstByStatus(ShipmentStatus.RETURNED).map(Shipment::getTrackingNumber).orElse("none"));
    }

    @Test
    @DisplayName("findDistinctSenderNames lists each sender once in alphabetical order, ignoring case")
    void distinctSenderNames() {
        assertEquals(List.of("Alpha Cargo", "beta Logistik"), sampleRepository().findDistinctSenderNames());
    }

    @Test
    @DisplayName("findHeaviest limits the result and validates the count")
    void heaviest() {
        ShipmentRepository repo = sampleRepository();

        assertEquals(List.of("EXP-004", "TRK-001"), trackingNumbers(repo.findHeaviest(2)));
        assertTrue(repo.findHeaviest(0).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> repo.findHeaviest(-5));
    }

    @Test
    @DisplayName("countByStatus and averageWeightByCargoType give the expected groups")
    void groupingAndCounting() {
        ShipmentRepository repo = sampleRepository();

        Map<ShipmentStatus, Long> counts = repo.countByStatus();
        assertEquals(3, counts.size());
        assertEquals(2L, counts.get(ShipmentStatus.REGISTERED).longValue());

        Map<CargoType, Double> averages = repo.averageWeightByCargoType();
        assertEquals(2, averages.size());
        assertEquals(2000.0, averages.get(CargoType.STANDARD).doubleValue(), 0.0001);
        assertEquals(575.25, averages.get(CargoType.FRAGILE).doubleValue(), 0.0001);
    }

    @Test
    @DisplayName("Aggregation on an empty repository does not fail and returns meaningful values")
    void emptyRepositoryAggregation() {
        ShipmentRepository empty = new ShipmentRepository();

        assertTrue(empty.countByStatus().isEmpty());
        assertTrue(empty.averageWeightByCargoType().isEmpty());
        assertEquals(OptionalDouble.empty(), empty.findMaxCargoWeightKg());
        assertEquals(2800.0, sampleRepository().findMaxCargoWeightKg().orElse(0.0));
    }
}
