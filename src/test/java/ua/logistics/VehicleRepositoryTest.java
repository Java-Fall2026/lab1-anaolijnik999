package ua.logistics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.logistics.model.Vehicle;
import ua.logistics.repository.VehicleRepository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleRepositoryTest {

    private static List<String> vins(List<Vehicle> vehicles) {
        return vehicles.stream().map(Vehicle::vinCode).toList();
    }

    private static VehicleRepository sampleRepository() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("V-1", "MAN TGX", 10000.0));
        repo.add(new Vehicle("V-2", "Volvo FH", 16500.75));
        repo.add(new Vehicle("V-3", "Volvo FH16", 20000.0));
        repo.add(new Vehicle("V-4", "MAN TGX", 18000.4));
        return repo;
    }

    @Test
    @DisplayName("Model search is partial and ignores case; no match gives an empty list")
    void searchByModelContaining() {
        VehicleRepository repo = sampleRepository();

        assertEquals(List.of("V-2", "V-3"), vins(repo.findByModelContaining("vOlVo")));
        assertEquals(List.of("V-3"), vins(repo.findByModelContaining("fh16")));
        assertTrue(repo.findByModelContaining("Kamaz").isEmpty());
    }

    @Test
    @DisplayName("Weight range search is inclusive and excludes values just outside the bounds")
    void searchByWeightRange() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("V-LOW", "MAN", 9999.9));
        repo.add(new Vehicle("V-MIN", "MAN", 10000.0));
        repo.add(new Vehicle("V-MAX", "MAN", 15000.0));
        repo.add(new Vehicle("V-HIGH", "MAN", 15000.1));

        assertEquals(List.of("V-MIN", "V-MAX"), vins(repo.findByMaxWeightBetween(10000.0, 15000.0)));
    }

    @Test
    @DisplayName("Weight range search rejects a minimum greater than the maximum")
    void searchByWeightRangeRejectsReversedBounds() {
        VehicleRepository repo = sampleRepository();

        assertThrows(IllegalArgumentException.class, () -> repo.findByMaxWeightBetween(20000.0, 10000.0));
    }

    @Test
    @DisplayName("Two-condition search excludes vehicles that satisfy only one condition")
    void searchByModelAndMinWeight() {
        VehicleRepository repo = sampleRepository();

        // V-1 matches only the model, V-2 and V-3 match only the weight.
        assertEquals(List.of("V-4"), vins(repo.findByModelContainingAndMinWeight("MAN", 15000.0)));
    }

    @Test
    @DisplayName("Single-vehicle search returns Optional.empty when nothing matches")
    void findFirstByModel() {
        VehicleRepository repo = sampleRepository();

        assertTrue(repo.findFirstByModel("Kamaz").isEmpty());
        Optional<Vehicle> found = repo.findFirstByModel("man tgx");
        assertEquals("V-1", found.map(Vehicle::vinCode).orElse("none"));
    }

    @Test
    @DisplayName("findDistinctModels lists each model once in alphabetical order")
    void distinctModels() {
        assertEquals(List.of("MAN TGX", "Volvo FH", "Volvo FH16"), sampleRepository().findDistinctModels());
    }

    @Test
    @DisplayName("findTopByMaxWeight limits the result and validates the count")
    void topByMaxWeight() {
        VehicleRepository repo = sampleRepository();

        assertEquals(List.of("V-3", "V-4"), vins(repo.findTopByMaxWeight(2)));
        assertTrue(repo.findTopByMaxWeight(0).isEmpty());
        assertEquals(4, repo.findTopByMaxWeight(100).size());
        assertThrows(IllegalArgumentException.class, () -> repo.findTopByMaxWeight(-1));
    }

    @Test
    @DisplayName("groupBy model gives the expected number of groups and group size")
    void groupByModel() {
        Map<String, List<Vehicle>> groups = sampleRepository().groupByModel();

        assertEquals(3, groups.size());
        assertEquals(2, groups.get("MAN TGX").size());
        assertEquals(List.of("MAN TGX", "Volvo FH", "Volvo FH16"), List.copyOf(groups.keySet()));
    }

    @Test
    @DisplayName("Aggregation and grouping on an empty repository do not fail")
    void emptyRepositoryAggregation() {
        VehicleRepository empty = new VehicleRepository();

        assertEquals(0.0, empty.totalCapacityKg());
        assertTrue(empty.groupByModel().isEmpty());
        assertTrue(empty.findDistinctModels().isEmpty());
        assertTrue(empty.findTopByMaxWeight(3).isEmpty());
    }

    @Test
    @DisplayName("totalCapacityKg sums the maximum weight of all vehicles")
    void totalCapacity() {
        assertEquals(64501.15, sampleRepository().totalCapacityKg(), 0.0001);
    }
}
