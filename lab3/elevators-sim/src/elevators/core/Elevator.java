package elevators.core;

import elevators.config.SimulationConfig;
import elevators.model.Direction;
import elevators.model.HallCall;
import elevators.model.Passenger;
import elevators.stats.Statistics;
import elevators.util.SimLog;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;


public final class Elevator implements Runnable {
    private final int id;
    private final int capacityKg;
    private final Building building;
    private final Dispatcher dispatcher;
    private final SimulationConfig cfg;
    private final Statistics stats;

    private int floor = 1;
    private Direction direction = Direction.IDLE;
    private int weightKg = 0;
    private final List<Passenger> onboard = new ArrayList<>();
    private final Set<HallCall> calls = new LinkedHashSet<>();
    private boolean skipStopOnce = false;

    public Elevator(int id, int capacityKg, Building building, Dispatcher dispatcher,
                    SimulationConfig cfg, Statistics stats) {
        this.id = id;
        this.capacityKg = capacityKg;
        this.building = building;
        this.dispatcher = dispatcher;
        this.cfg = cfg;
        this.stats = stats;
    }

    int id() { return id; }
    int capacityKg() { return capacityKg; }
    int floor() { return floor; }
    Direction direction() { return direction; }
    int weightKg() { return weightKg; }
    boolean hasCall(HallCall call) { return calls.contains(call); }
    void addCall(HallCall call) { calls.add(call); }

    Set<Integer> stopFloors() {
        Set<Integer> result = new TreeSet<>();
        for (Passenger p : onboard) {
            result.add(p.targetFloor());
        }
        for (HallCall c : calls) {
            result.add(c.floor());
        }
        return result;
    }

    @Override
    public void run() {
        SimLog.log("Лифт %d запущен (грузоподъёмность %d кг)", id, capacityKg);
        try {
            loop();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        SimLog.log("Лифт %d остановлен", id);
    }

    private void loop() throws InterruptedException {
        while (true) {
            long pauseMs = 0;
            int moveDelta = 0;

            building.lock();
            try {
                calls.removeIf(c -> !building.hasWaiting(c.floor(), c.direction()));

                if (onboard.isEmpty() && calls.isEmpty()) {
                    direction = Direction.IDLE;
                    skipStopOnce = false;
                    if (building.isShutdown()) {
                        return;
                    }
                    building.awaitWork();
                    continue;
                }

                if (!skipStopOnce && shouldStopHere()) {
                    handleStop();
                    skipStopOnce = true;
                    pauseMs = cfg.doorMs;
                } else {
                    Direction next = chooseMoveDirection();
                    if (next == Direction.IDLE) {
                        skipStopOnce = false;
                        direction = Direction.IDLE;
                        continue;
                    }
                    direction = next;
                    moveDelta = next.delta();
                    pauseMs = cfg.floorTravelMs;
                }
            } finally {
                building.unlock();
            }

            Thread.sleep(pauseMs);

            if (moveDelta != 0) {
                building.lock();
                try {
                    floor += moveDelta;
                    skipStopOnce = false;
                    stats.recordMove(id);
                } finally {
                    building.unlock();
                }
            }
        }
    }

    private boolean shouldStopHere() {
        for (Passenger p : onboard) {
            if (p.targetFloor() == floor) {
                return true;
            }
        }
        for (HallCall c : calls) {
            if (c.floor() == floor) {
                return true;
            }
        }
        if (direction != Direction.IDLE) {
            for (Passenger p : building.waiting(floor, direction)) {
                if (weightKg + p.weightKg() <= capacityKg) {
                    return true;
                }
            }
        }
        return false;
    }

    private void handleStop() {
        int out = 0;
        Iterator<Passenger> it = onboard.iterator();
        while (it.hasNext()) {
            Passenger p = it.next();
            if (p.targetFloor() == floor) {
                it.remove();
                weightKg -= p.weightKg();
                p.markDelivered(SimLog.nowMs());
                stats.recordDelivered(p);
                out++;
            }
        }

        direction = decideDirection();
        int in = 0;
        boolean overload = false;

        if (direction != Direction.IDLE) {
            List<Passenger> queue = building.waiting(floor, direction);
            Iterator<Passenger> qi = queue.iterator();
            while (qi.hasNext()) {
                Passenger p = qi.next();
                if (weightKg + p.weightKg() <= capacityKg) {
                    qi.remove();
                    onboard.add(p);
                    weightKg += p.weightKg();
                    p.markBoarded(SimLog.nowMs(), id);
                    in++;
                } else {
                    overload = true;
                }
            }

            HallCall served = new HallCall(floor, direction);
            calls.remove(served);
            if (!queue.isEmpty()) {
                dispatcher.assignLocked(served, this);
            }
        }

        stats.recordStop(id, weightKg, overload);
        SimLog.log("Лифт %d: этаж %d, вышли %d, вошли %d, вес %d/%d кг%s, едет: %s",
                id, floor, out, in, weightKg, capacityKg,
                overload ? " (ПЕРЕГРУЗ - часть пассажиров осталась)" : "", direction.title());
    }

    private Direction decideDirection() {
        boolean hereUp = building.hasWaiting(floor, Direction.UP);
        boolean hereDown = building.hasWaiting(floor, Direction.DOWN);
        boolean up = false;
        boolean down = false;
        for (int s : stopFloors()) {
            if (s > floor) {
                up = true;
            } else if (s < floor) {
                down = true;
            }
        }
        switch (direction) {
            case UP:
                if (hereUp || up) return Direction.UP;
                if (hereDown || down) return Direction.DOWN;
                return Direction.IDLE;
            case DOWN:
                if (hereDown || down) return Direction.DOWN;
                if (hereUp || up) return Direction.UP;
                return Direction.IDLE;
            default:
                if (hereUp) return Direction.UP;
                if (hereDown) return Direction.DOWN;
                return nearestStopDirection();
        }
    }

    private Direction chooseMoveDirection() {
        boolean up = false;
        boolean down = false;
        for (int s : stopFloors()) {
            if (s > floor) {
                up = true;
            } else if (s < floor) {
                down = true;
            }
        }
        if (up && down) {
            return direction != Direction.IDLE ? direction : nearestStopDirection();
        }
        if (up) return Direction.UP;
        if (down) return Direction.DOWN;
        return Direction.IDLE;
    }

    private Direction nearestStopDirection() {
        int bestDistance = Integer.MAX_VALUE;
        Direction best = Direction.IDLE;
        for (int s : stopFloors()) {
            int d = Math.abs(s - floor);
            if (d != 0 && d < bestDistance) {
                bestDistance = d;
                best = Direction.between(floor, s);
            }
        }
        return best;
    }
}
