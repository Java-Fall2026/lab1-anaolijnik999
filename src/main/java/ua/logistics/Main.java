package ua.logistics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.logistics.loader.VehicleLoader;
import ua.logistics.model.CargoType;
import ua.logistics.model.Client;
import ua.logistics.model.Shipment;
import ua.logistics.model.ShipmentStatus;
import ua.logistics.model.Vehicle;
import ua.logistics.repository.ShipmentRepository;
import ua.logistics.repository.SortOrder;
import ua.logistics.repository.VehicleRepository;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Demonstration of Lab 5: Comparable, Comparator and Stream API on top of the repositories.
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("Starting Lab 5 demonstration");

        VehicleRepository vehicleRepo = new VehicleRepository();
        ShipmentRepository shipmentRepo = new ShipmentRepository();

        fillRepositories(vehicleRepo, shipmentRepo);
        demonstrateSorting(vehicleRepo, shipmentRepo);
        demonstrateIdentitySorting(vehicleRepo);
        demonstrateTreeSet();
        demonstrateSearch(vehicleRepo, shipmentRepo);
        demonstrateOptional(vehicleRepo, shipmentRepo);
        demonstrateGroupingAndAggregation(vehicleRepo, shipmentRepo);
        demonstrateConsumedStream(vehicleRepo);
        demonstrateLogging(shipmentRepo);

        log.info("Finished Lab 5 demonstration");
    }

    // 1. Filling both repositories
    private static void fillRepositories(VehicleRepository vehicleRepo, ShipmentRepository shipmentRepo) {
        System.out.println("=== 1. Наповнення репозиторіїв ===");

        List<Vehicle> fromCsv = VehicleLoader.loadVehicles(Path.of("data", "vehicles.csv"));
        fromCsv.forEach(vehicle -> {
            if (!vehicleRepo.addIfAbsent(vehicle)) {
                System.out.println("Дублікат із CSV відхилено, VIN: " + vehicle.vinCode());
            }
        });
        Stream.of(
                new Vehicle("WVW55555555555555", "MAN TGX", 18000.4),
                new Vehicle("YV166666666666666", "Volvo FH16", 20000.0),
                new Vehicle("VF777777777777777", "Volvo FH", 16500.75),
                new Vehicle("WDB88888888888888", "Scania R450", 17999.9)
        ).forEach(vehicleRepo::add);

        Client cargoPlus = new Client("12345678", "Cargo Plus", "+380501112233");
        Client dnipro = new Client("33334444", "Dnipro Logistik", "+380679876543");
        Client nova = new Client("55556666", "Nova Cargo", "+380931234567");
        Stream.of(
                new Shipment("TRK-001", cargoPlus, CargoType.STANDARD, 1200.0, LocalDate.of(2025, 11, 3), ShipmentStatus.DELIVERED),
                new Shipment("TRK-002", cargoPlus, CargoType.FRAGILE, 350.5, LocalDate.of(2025, 11, 10), ShipmentStatus.IN_TRANSIT),
                new Shipment("TRK-003", dnipro, CargoType.FRAGILE, 350.9, LocalDate.of(2025, 11, 10), ShipmentStatus.REGISTERED),
                new Shipment("TRK-004", nova, CargoType.HAZARDOUS, 4800.0, LocalDate.of(2025, 11, 20), ShipmentStatus.IN_TRANSIT),
                new Shipment("TRK-005", nova, CargoType.PERISHABLE, 900.0, LocalDate.of(2025, 11, 25), ShipmentStatus.REGISTERED),
                new Shipment("TRK-006", cargoPlus, CargoType.STANDARD, 2750.25, LocalDate.of(2025, 12, 1), ShipmentStatus.DELIVERED)
        ).forEach(shipmentRepo::add);

        System.out.println("Транспорту в репозиторії: " + vehicleRepo.size());
        System.out.println("Відправлень у репозиторії: " + shipmentRepo.size());
    }

    // 2. Natural order and domain criteria (two of them are multi-level)
    private static void demonstrateSorting(VehicleRepository vehicleRepo, ShipmentRepository shipmentRepo) {
        System.out.println("\n=== 2. Сортування ===");

        printVehicles("Транспорт, природний порядок (вага, VIN, модель)",
                vehicleRepo.findAllSorted(Comparator.naturalOrder()));
        printVehicles("Транспорт за вагою (спадання)",
                vehicleRepo.sortByMaxWeightDescending());
        printVehicles("Транспорт: модель за алфавітом, потім вага за спаданням (багаторівневе)",
                vehicleRepo.sortByModelThenMaxWeightDescending());

        printShipments("Відправлення, природний порядок (за номером)",
                shipmentRepo.findAllSorted(Comparator.naturalOrder()));
        printShipments("Відправлення за вагою (зростання)",
                shipmentRepo.sortByWeightAscending());
        printShipments("Відправлення: статус, потім дата за спаданням (багаторівневе)",
                shipmentRepo.sortByStatusThenCreationDateDescending());
    }

    // 3. findAllSortedByIdentity in both directions
    private static void demonstrateIdentitySorting(VehicleRepository vehicleRepo) {
        System.out.println("\n=== 3. Сортування за ідентифікатором ===");
        printVehicles("VIN за зростанням (ASC)", vehicleRepo.findAllSortedByIdentity(SortOrder.ASC));
        printVehicles("VIN за спаданням (DESC)", vehicleRepo.findAllSortedByIdentity(SortOrder.DESC));
    }

    // 4. TreeSet with a comparator that disagrees with equals
    private static void demonstrateTreeSet() {
        System.out.println("\n=== 4. TreeSet із власним компаратором ===");

        Vehicle daf = new Vehicle("TREE-00000000001", "DAF XF", 19000.0);
        Vehicle iveco = new Vehicle("TREE-00000000002", "Iveco S-Way", 19000.0);
        Comparator<Vehicle> byWeightOnly = Comparator.comparingDouble(Vehicle::maxWeightKg);

        TreeSet<Vehicle> weightSet = new TreeSet<>(byWeightOnly);
        boolean dafAdded = weightSet.add(daf);
        boolean ivecoAdded = weightSet.add(iveco);

        System.out.println("Авто різні за equals: " + !daf.equals(iveco));
        System.out.println("Компаратор за вагою вважає їх рівними: " + (byWeightOnly.compare(daf, iveco) == 0));
        System.out.println("Перший додано: " + dafAdded + ", другий додано: " + ivecoAdded);
        System.out.println("Розмір TreeSet із компаратором за вагою: " + weightSet.size());

        TreeSet<Vehicle> naturalSet = new TreeSet<>(Comparator.naturalOrder());
        naturalSet.add(daf);
        naturalSet.add(iveco);
        System.out.println("Розмір TreeSet із природним порядком (узгодженим з equals): " + naturalSet.size());
    }

    // 5. Every search criterion
    private static void demonstrateSearch(VehicleRepository vehicleRepo, ShipmentRepository shipmentRepo) {
        System.out.println("\n=== 5. Пошук через Stream API ===");

        printVehicles("Модель містить 'volvo'", vehicleRepo.findByModelContaining("volvo"));
        printVehicles("Вантажопідйомність від 16000.0 до 18000.0 кг", vehicleRepo.findByMaxWeightBetween(16000.0, 18000.0));
        printVehicles("Модель містить 'MAN' і вантажопідйомність >= 15000.0",
                vehicleRepo.findByModelContainingAndMinWeight("MAN", 15000.0));
        System.out.println("Унікальні моделі: " + vehicleRepo.findDistinctModels());
        printVehicles("Топ-3 за вантажопідйомністю", vehicleRepo.findTopByMaxWeight(3));

        printShipments("Номер містить '00'", shipmentRepo.findByTrackingNumberContaining("00"));
        printShipments("Створені з 2025-11-10 до 2025-11-25",
                shipmentRepo.findByCreationDateBetween(LocalDate.of(2025, 11, 10), LocalDate.of(2025, 11, 25)));
        printShipments("Тип FRAGILE і вага >= 350.7 кг",
                shipmentRepo.findByCargoTypeAndMinWeight(CargoType.FRAGILE, 350.7));
        System.out.println("Унікальні відправники: " + shipmentRepo.findDistinctSenderNames());
        printShipments("Топ-2 за вагою вантажу", shipmentRepo.findHeaviest(2));
    }

    // 6. Results that may be missing: Optional is unwrapped without isPresent() + get()
    private static void demonstrateOptional(VehicleRepository vehicleRepo, ShipmentRepository shipmentRepo) {
        System.out.println("\n=== 6. Результат, якого може не бути (Optional) ===");

        String missingModel = vehicleRepo.findFirstByModel("Kamaz")
                .map(Vehicle::vinCode)
                .orElse("не знайдено");
        System.out.println("VIN першого авто моделі 'Kamaz': " + missingModel);

        String existingModel = vehicleRepo.findFirstByModel("scania r450")
                .map(vehicle -> vehicle.vinCode() + " (" + vehicle.model() + ")")
                .orElseGet(() -> "не знайдено");
        System.out.println("Перше авто моделі 'scania r450': " + existingModel);

        shipmentRepo.findFirstByStatus(ShipmentStatus.IN_TRANSIT)
                .ifPresent(shipment -> System.out.println("Перше відправлення в дорозі: " + describe(shipment)));
        shipmentRepo.findFirstByStatus(ShipmentStatus.RETURNED)
                .ifPresentOrElse(
                        shipment -> System.out.println("Повернене відправлення: " + describe(shipment)),
                        () -> System.out.println("Повернених відправлень немає"));

        try {
            shipmentRepo.findFirstByStatus(ShipmentStatus.RETURNED)
                    .orElseThrow(() -> new IllegalStateException("No returned shipment in the repository"));
        } catch (IllegalStateException ex) {
            log.warn("Expected failure of orElseThrow: {}", ex.getMessage());
            System.out.println("orElseThrow кинув виключення, програма продовжує роботу");
        }
    }

    // 7. Grouping and aggregation
    private static void demonstrateGroupingAndAggregation(VehicleRepository vehicleRepo, ShipmentRepository shipmentRepo) {
        System.out.println("\n=== 7. Групування й агрегація ===");

        System.out.println("Транспорт за моделями (Map<модель, список>):");
        vehicleRepo.groupByModel().forEach((model, vehicles) ->
                System.out.println("  " + model + " -> " + vehicles.stream().map(Vehicle::vinCode).toList()));

        System.out.println("Кількість відправлень за статусом: " + shipmentRepo.countByStatus());
        System.out.println("Середня вага за типом вантажу: " + shipmentRepo.averageWeightByCargoType());
        System.out.println("Сумарна вантажопідйомність парку: "
                + String.format(Locale.ROOT, "%.2f", vehicleRepo.totalCapacityKg()) + " кг");
        System.out.println("Найбільша вага вантажу: "
                + shipmentRepo.findMaxCargoWeightKg().orElse(0.0) + " кг");
    }

    // 8. A stream can be traversed only once
    private static void demonstrateConsumedStream(VehicleRepository vehicleRepo) {
        System.out.println("\n=== 8. Повторне використання стріму ===");

        Stream<Vehicle> stream = vehicleRepo.stream();
        long firstPass = stream.count();
        System.out.println("Перший прохід, елементів: " + firstPass);
        try {
            long secondPass = stream.count();
            System.out.println("Другий прохід, елементів: " + secondPass);
        } catch (IllegalStateException ex) {
            log.warn("Attempt to reuse an already consumed stream: {}", ex.getMessage());
            System.out.println("Стрім уже спожито, виключення перехоплено: " + ex.getMessage());
        }
    }

    // 9. Logging: INFO and WARN come from the operations above, ERROR is triggered here
    private static void demonstrateLogging(ShipmentRepository shipmentRepo) {
        System.out.println("\n=== 9. Логування ===");
        System.out.println("INFO: кожне сортування й успішний пошук; WARN: порожній результат пошуку.");
        try {
            shipmentRepo.findByCreationDateBetween(LocalDate.of(2025, 12, 1), LocalDate.of(2025, 11, 1));
        } catch (IllegalArgumentException ex) {
            System.out.println("ERROR: некоректний діапазон дат відхилено: " + ex.getMessage());
        }
    }

    private static void printVehicles(String title, List<Vehicle> vehicles) {
        System.out.println(title + " (" + vehicles.size() + "):");
        vehicles.forEach(vehicle -> System.out.println("  " + describe(vehicle)));
    }

    private static void printShipments(String title, List<Shipment> shipments) {
        System.out.println(title + " (" + shipments.size() + "):");
        shipments.forEach(shipment -> System.out.println("  " + describe(shipment)));
    }

    private static String describe(Vehicle vehicle) {
        return vehicle.vinCode() + " | " + vehicle.model() + " | " + vehicle.maxWeightKg() + " кг";
    }

    private static String describe(Shipment shipment) {
        return shipment.getTrackingNumber() + " | " + shipment.getSender().companyName()
                + " | " + shipment.getCargoType() + " | " + shipment.getCargoWeightKg() + " кг"
                + " | " + shipment.getCreationDate() + " | " + shipment.getStatus();
    }
}
