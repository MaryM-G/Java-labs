package elevators.core;

import elevators.config.SimulationConfig;
import elevators.stats.ReportWriter;
import elevators.stats.Statistics;
import elevators.util.SimLog;

import java.util.ArrayList;
import java.util.List;

public final class Simulation {
    private final SimulationConfig cfg;
    private final Building building;
    private final Dispatcher dispatcher;
    private final Statistics stats;
    private final List<Elevator> elevators = new ArrayList<>();
    private final List<Thread> threads = new ArrayList<>();

    public Simulation(SimulationConfig cfg) {
        this.cfg = cfg;
        this.stats = new Statistics();
        this.building = new Building(cfg.floors);
        this.dispatcher = new Dispatcher(building, cfg);
    }

    public void run() throws InterruptedException {
        SimLog.setVerbose(true);
        SimLog.log("Симуляция запущена: этажей=%d, лифтов=%d, пассажиров=%d",
                cfg.floors, cfg.elevatorCapacitiesKg.size(), cfg.totalPassengers);

        for (int i = 0; i < cfg.elevatorCapacitiesKg.size(); i++) {
            Elevator e = new Elevator(i + 1, cfg.elevatorCapacitiesKg.get(i),
                    building, dispatcher, cfg, stats);
            elevators.add(e);
            building.register(e);
            Thread t = new Thread(e, "Elevator-" + (i + 1));
            threads.add(t);
            t.start();
        }

        PassengerGenerator generator = new PassengerGenerator(cfg, dispatcher, stats);
        Thread genThread = new Thread(generator, "PassengerGenerator");
        threads.add(genThread);
        genThread.start();

        genThread.join();

        long deadline = System.currentTimeMillis() + 60_000;
        while (stats.delivered() < cfg.totalPassengers && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }

        building.shutdown();
        for (Thread t : threads) {
            if (t != genThread) {
                t.join(5_000);
            }
        }

        SimLog.log("Симуляция завершена");
        ReportWriter.write(cfg, stats);
    }
}