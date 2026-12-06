package ua.logistics;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.logistics.model.Vehicle;
import ua.logistics.repository.VehicleRepository;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StreamAccessTest {

    @Test
    @DisplayName("Reusing an already consumed stream throws IllegalStateException")
    void consumedStreamCannotBeReused() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("VIN-1", "MAN TGX", 10000.0));
        Stream<Vehicle> stream = repo.stream();

        assertEquals(1L, stream.count());
        assertThrows(IllegalStateException.class, stream::count);
    }

    @Test
    @DisplayName("stream() reads current repository contents while findAll() is an independent snapshot")
    void streamIsLiveFindAllIsSnapshot() {
        VehicleRepository repo = new VehicleRepository();
        repo.add(new Vehicle("VIN-1", "MAN TGX", 10000.0));
        List<Vehicle> snapshot = repo.findAll();

        repo.add(new Vehicle("VIN-2", "Volvo FH", 12000.0));

        assertEquals(1, snapshot.size());
        assertEquals(2L, repo.stream().count());
    }
}
