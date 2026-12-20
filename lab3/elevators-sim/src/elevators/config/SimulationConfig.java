package elevators.config;

import java.util.List;

public final class SimulationConfig {
    public final int floors;
    public final int totalPassengers;
    public final int minIntervalMs;
    public final int maxIntervalMs;
    public final double lobbyProbability;
    public final int minWeightKg;
    public final int maxWeightKg;
    public final long seed;
    public final int doorMs;
    public final int floorTravelMs;
    public final List<Integer> elevatorCapacitiesKg;

    public SimulationConfig(int floors, int totalPassengers, int minIntervalMs, int maxIntervalMs,
                            double lobbyProbability, int minWeightKg, int maxWeightKg,
                            long seed, int doorMs, int floorTravelMs,
                            List<Integer> elevatorCapacitiesKg) {
        validate(floors, totalPassengers, minIntervalMs, maxIntervalMs,
                lobbyProbability, minWeightKg, maxWeightKg, doorMs, floorTravelMs, elevatorCapacitiesKg);
        this.floors = floors;
        this.totalPassengers = totalPassengers;
        this.minIntervalMs = minIntervalMs;
        this.maxIntervalMs = maxIntervalMs;
        this.lobbyProbability = lobbyProbability;
        this.minWeightKg = minWeightKg;
        this.maxWeightKg = maxWeightKg;
        this.seed = seed;
        this.doorMs = doorMs;
        this.floorTravelMs = floorTravelMs;
        this.elevatorCapacitiesKg = List.copyOf(elevatorCapacitiesKg);
    }

    private static void validate(int floors, int totalPassengers, int minIntervalMs, int maxIntervalMs,
                                 double lobbyProbability, int minWeightKg, int maxWeightKg,
                                 int doorMs, int floorTravelMs, List<Integer> capacities) {
        if (floors < 2) throw new IllegalArgumentException("Этажей должно быть >= 2");
        if (totalPassengers < 1) throw new IllegalArgumentException("Пассажиров должно быть >= 1");
        if (minIntervalMs < 0 || maxIntervalMs < minIntervalMs)
            throw new IllegalArgumentException("Некорректный интервал генерации");
        if (lobbyProbability < 0 || lobbyProbability > 1)
            throw new IllegalArgumentException("lobbyProbability должно быть в [0,1]");
        if (minWeightKg <= 0 || maxWeightKg < minWeightKg)
            throw new IllegalArgumentException("Некорректный вес пассажира");
        if (doorMs < 0 || floorTravelMs <= 0)
            throw new IllegalArgumentException("Некорректные тайминги");
        if (capacities == null || capacities.isEmpty())
            throw new IllegalArgumentException("Нужен хотя бы один лифт");
        for (int c : capacities) {
            if (c <= 0) throw new IllegalArgumentException("Грузоподъёмность должна быть > 0");
        }
    }
}