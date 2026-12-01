package ua.logistics.repository;

import ua.logistics.model.Vehicle;

import java.util.List;

public class SearchBenchmark {

    private static final int ITEM_COUNT = 100_000;
    private static final int WARMUP_ITERATIONS = 5_000;
    private static final int MAP_BATCH_SIZE = 10_000;
    private static final int LIST_BATCH_SIZE = 100;
    private static final int ROUNDS = 7;

    public static void main(String[] args) {
        GenericRepository<Vehicle> repo = new GenericRepository<>("BenchmarkVehicles", Vehicle::vinCode);

        for (int i = 0; i < ITEM_COUNT; i++) {
            String vin = String.format("VIN%07d0000000", i);
            repo.add(new Vehicle(vin, "Model-" + i, 10000.0 + (i % 5000)));
        }

        List<Vehicle> snapshotList = repo.findAll();
        String firstId = snapshotList.get(0).vinCode();
        String lastId = snapshotList.get(snapshotList.size() - 1).vinCode();
        String missingId = "VIN9999999999999";

        for (int i = 0; i < WARMUP_ITERATIONS; i++) {
            repo.findByIdentity(firstId);
            repo.findByIdentity(lastId);
            repo.findByIdentity(missingId);
            findInList(snapshotList, firstId);
            findInList(snapshotList, lastId);
            findInList(snapshotList, missingId);
        }

        long bestMapFirst = measureMapNsPerOp(repo, firstId);
        long bestListFirst = measureListNsPerOp(snapshotList, firstId);

        long bestMapLast = measureMapNsPerOp(repo, lastId);
        long bestListLast = measureListNsPerOp(snapshotList, lastId);

        long bestMapMissing = measureMapNsPerOp(repo, missingId);
        long bestListMissing = measureListNsPerOp(snapshotList, missingId);

        System.out.println("First element   | Map: " + bestMapFirst + " ns | List: " + bestListFirst + " ns");
        System.out.println("Last element    | Map: " + bestMapLast + " ns | List: " + bestListLast + " ns");
        System.out.println("Missing element | Map: " + bestMapMissing + " ns | List: " + bestListMissing + " ns");
    }

    private static long measureMapNsPerOp(GenericRepository<Vehicle> repo, String id) {
        long best = Long.MAX_VALUE;
        for (int r = 0; r < ROUNDS; r++) {
            long start = System.nanoTime();
            for (int i = 0; i < MAP_BATCH_SIZE; i++) {
                repo.findByIdentity(id);
            }
            long elapsed = System.nanoTime() - start;
            long perOp = elapsed / MAP_BATCH_SIZE;
            if (perOp < best) {
                best = perOp;
            }
        }
        return best;
    }

    private static long measureListNsPerOp(List<Vehicle> list, String id) {
        long best = Long.MAX_VALUE;
        for (int r = 0; r < ROUNDS; r++) {
            long start = System.nanoTime();
            for (int i = 0; i < LIST_BATCH_SIZE; i++) {
                findInList(list, id);
            }
            long elapsed = System.nanoTime() - start;
            long perOp = elapsed / LIST_BATCH_SIZE;
            if (perOp < best) {
                best = perOp;
            }
        }
        return best;
    }

    private static Vehicle findInList(List<Vehicle> list, String id) {
        for (Vehicle v : list) {
            if (v.vinCode().equals(id)) {
                return v;
            }
        }
        return null;
    }
}