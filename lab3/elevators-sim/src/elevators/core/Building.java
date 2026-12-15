package elevators.core;

import elevators.model.Direction;
import elevators.model.Passenger;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;


public final class Building {
    private final int floors;
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition workAvailable = lock.newCondition();
    private final List<List<Passenger>> waitingUp = new ArrayList<>();
    private final List<List<Passenger>> waitingDown = new ArrayList<>();
    private final List<Elevator> elevators = new ArrayList<>();
    private boolean shutdown;

    public Building(int floors) {
        this.floors = floors;
        for (int i = 0; i <= floors; i++) {
            waitingUp.add(new LinkedList<>());
            waitingDown.add(new LinkedList<>());
        }
    }

    public int floors() { return floors; }

    public void lock() { lock.lock(); }

    public void unlock() { lock.unlock(); }

    void register(Elevator elevator) {
        lock.lock();
        try {
            elevators.add(elevator);
        } finally {
            lock.unlock();
        }
    }

    List<Elevator> elevators() { return elevators; }

    void addWaiting(Passenger p) {
        waiting(p.originFloor(), p.direction()).add(p);
    }


    List<Passenger> waiting(int floor, Direction direction) {
        return direction == Direction.UP ? waitingUp.get(floor) : waitingDown.get(floor);
    }

    boolean hasWaiting(int floor, Direction direction) {
        return !waiting(floor, direction).isEmpty();
    }

    void signalWork() { workAvailable.signalAll(); }


    void awaitWork() throws InterruptedException {
        workAvailable.await(200, TimeUnit.MILLISECONDS);
    }

    public void shutdown() {
        lock.lock();
        try {
            shutdown = true;
            workAvailable.signalAll();
        } finally {
            lock.unlock();
        }
    }

    boolean isShutdown() { return shutdown; }
}
