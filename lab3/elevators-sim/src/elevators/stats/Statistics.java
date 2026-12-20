package elevators.stats;

import elevators.model.Passenger;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class Statistics {
    private final AtomicInteger generated = new AtomicInteger();
    private final AtomicInteger delivered = new AtomicInteger();
    private final AtomicInteger moves = new AtomicInteger();
    private final AtomicInteger overloadEvents = new AtomicInteger();
    private final AtomicLong totalWaitMs = new AtomicLong();
    private final AtomicLong maxWaitMs = new AtomicLong();
    private final AtomicLong totalTravelMs = new AtomicLong();
    private final AtomicLong maxTravelMs = new AtomicLong();
    private final List<Passenger> deliveredPassengers = new ArrayList<>();

    public void recordGenerated() {
        generated.incrementAndGet();
    }

    public void recordMove(int elevatorId) {
        moves.incrementAndGet();
    }

    public void recordStop(int elevatorId, int weightKg, boolean overload) {
        if (overload) overloadEvents.incrementAndGet();
    }

    public synchronized void recordDelivered(Passenger p) {
        delivered.incrementAndGet();
        deliveredPassengers.add(p);

        long wait = p.waitTimeMs();
        if (wait >= 0) {
            totalWaitMs.addAndGet(wait);
            maxWaitMs.accumulateAndGet(wait, Math::max);
        }
        long travel = p.travelTimeMs();
        if (travel >= 0) {
            totalTravelMs.addAndGet(travel);
            maxTravelMs.accumulateAndGet(travel, Math::max);
        }
    }

    public int generated() { return generated.get(); }
    public int delivered() { return delivered.get(); }
    public int moves() { return moves.get(); }
    public int overloadEvents() { return overloadEvents.get(); }

    public double avgWaitMs() {
        int d = delivered.get();
        return d == 0 ? 0 : (double) totalWaitMs.get() / d;
    }

    public long maxWaitMs() { return maxWaitMs.get(); }

    public double avgTravelMs() {
        int d = delivered.get();
        return d == 0 ? 0 : (double) totalTravelMs.get() / d;
    }

    public long maxTravelMs() { return maxTravelMs.get(); }

    public synchronized List<Passenger> deliveredPassengers() {
        return List.copyOf(deliveredPassengers);
    }
}