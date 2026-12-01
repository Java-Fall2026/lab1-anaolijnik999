package ua.logistics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.exception.DuplicateIdentityException;
import ua.logistics.loader.VehicleLoader;
import ua.logistics.model.CargoType;
import ua.logistics.model.Client;
import ua.logistics.model.Shipment;
import ua.logistics.model.ShipmentStatus;
import ua.logistics.model.Vehicle;
import ua.logistics.repository.GenericRepository;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("Starting repository demonstration");

        GenericRepository<Vehicle> vehicleRepo = new GenericRepository<>("Vehicles", Vehicle::vinCode);
        GenericRepository<Client> clientRepo = new GenericRepository<>("Clients", Client::taxId);
        GenericRepository<Shipment> shipmentRepo = new GenericRepository<>("Shipments", Shipment::getTrackingNumber);

        Client client1 = new Client("12345678", "Cargo Plus", "+380501112233");
        clientRepo.add(client1);

        Shipment shipment1 = new Shipment(
                "TRK-100", client1, CargoType.STANDARD, 1200.0, LocalDate.now(), ShipmentStatus.REGISTERED
        );
        shipmentRepo.add(shipment1);

        System.out.println("=== 1. Repository lookup across all repositories ===");
        Optional<Client> foundClient = clientRepo.findByIdentity("12345678");
        Optional<Client> missingClient = clientRepo.findByIdentity("99999999");
        System.out.println("Client '12345678' found: " + foundClient.isPresent());
        System.out.println("Client '99999999' found: " + missingClient.isPresent());

        Optional<Shipment> foundShipment = shipmentRepo.findByIdentity("TRK-100");
        Optional<Shipment> missingShipment = shipmentRepo.findByIdentity("TRK-UNKNOWN");
        System.out.println("Shipment 'TRK-100' found: " + foundShipment.isPresent());
        System.out.println("Shipment 'TRK-UNKNOWN' found: " + missingShipment.isPresent());

        System.out.println("\n=== 2. Populating vehicle repository from CSV ===");
        List<Vehicle> parsedVehicles = VehicleLoader.loadVehicles(Path.of("data", "vehicles.csv"));
        int addedFromCsv = 0;
        int rejectedDuplicateFromCsv = 0;
        for (Vehicle v : parsedVehicles) {
            if (vehicleRepo.addIfAbsent(v)) {
                addedFromCsv++;
            } else {
                rejectedDuplicateFromCsv++;
                System.out.println("Rejected duplicate vehicle row from CSV with VIN: " + v.vinCode());
            }
        }
        System.out.println("Added from CSV: " + addedFromCsv + ", rejected duplicates from CSV: " + rejectedDuplicateFromCsv);
        System.out.println("Vehicles in repository: " + vehicleRepo.size());

        Optional<Vehicle> foundVehicle = vehicleRepo.findByIdentity("1HGCR2F83HA000000");
        Optional<Vehicle> missingVehicle = vehicleRepo.findByIdentity("NONEXISTENTVIN000");
        System.out.println("Vehicle '1HGCR2F83HA000000' found: " + foundVehicle.isPresent());
        System.out.println("Vehicle 'NONEXISTENTVIN000' found: " + missingVehicle.isPresent());

        System.out.println("\n=== 3. Duplicates: add vs addIfAbsent ===");
        if (!parsedVehicles.isEmpty()) {
            Vehicle existing = parsedVehicles.get(0);
            boolean addedAgain = vehicleRepo.addIfAbsent(existing);
            System.out.println("addIfAbsent result for duplicate: " + addedAgain);

            try {
                vehicleRepo.add(existing);
            } catch (DuplicateIdentityException ex) {
                System.out.println("Caught exception on add: " + ex.getMessage());
            }
        }

        System.out.println("\n=== 4. Removing by identity ===");
        boolean removedExisting = shipmentRepo.removeByIdentity("TRK-100");
        boolean removedMissing = shipmentRepo.removeByIdentity("TRK-UNKNOWN");
        System.out.println("Removed existing shipment: " + removedExisting);
        System.out.println("Removed missing shipment: " + removedMissing);
    }
}