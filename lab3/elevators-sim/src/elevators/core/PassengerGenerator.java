package elevators.core;

import elevators.config.SimulationConfig;
import elevators.model.Passenger;
import elevators.stats.Statistics;
import elevators.util.SimLog;

import java.util.Random;


public final class PassengerGenerator implements Runnable {
    private final SimulationConfig cfg;
    private final Dispatcher dispatcher;
    private final Statistics stats;
    private final Random random;

    public PassengerGenerator(SimulationConfig cfg, Dispatcher dispatcher, Statistics stats) {
        this.cfg = cfg;
        this.dispatcher = dispatcher;
        this.stats = stats;
        this.random = new Random(cfg.seed);
    }

    @Override
    public void run() {
        try {
            for (int id = 1; id <= cfg.totalPassengers; id++) {
                Thread.sleep(between(cfg.minIntervalMs, cfg.maxIntervalMs));

                int origin = random.nextDouble() < cfg.lobbyProbability ? 1 : 1 + random.nextInt(cfg.floors);
                int target;
                do {
                    target = 1 + random.nextInt(cfg.floors);
                } while (target == origin);
                int weight = between(cfg.minWeightKg, cfg.maxWeightKg);

                Passenger p = new Passenger(id, weight, origin, target, SimLog.nowMs());
                stats.recordGenerated();
                SimLog.log("Вызов: %s, направление: %s", p, p.direction().title());
                dispatcher.submit(p);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private int between(int min, int max) {
        return min + (max > min ? random.nextInt(max - min + 1) : 0);
    }
}
