package elevators.core;

import elevators.config.SimulationConfig;
import elevators.model.Direction;
import elevators.model.HallCall;
import elevators.model.Passenger;
import elevators.util.SimLog;

import java.util.Collections;
import java.util.Set;


public final class Dispatcher {
    private final Building building;
    private final double stopPenaltyFloors;   

    public Dispatcher(Building building, SimulationConfig cfg) {
        this.building = building;
        this.stopPenaltyFloors = (double) cfg.doorMs / cfg.floorTravelMs;
    }

    public void submit(Passenger p) {
        building.lock();
        try {
            building.addWaiting(p);
            assignLocked(new HallCall(p.originFloor(), p.direction()), null);
            building.signalWork();
        } finally {
            building.unlock();
        }
    }

    void assignLocked(HallCall call, Elevator exclude) {
        for (Elevator e : building.elevators()) {
            if (e != exclude && e.hasCall(call)) {
                return;
            }
        }
        Elevator best = null;
        double bestCost = Double.MAX_VALUE;
        for (Elevator e : building.elevators()) {
            if (e == exclude) {
                continue;
            }
            double cost = estimateCost(e, call);
            if (cost < bestCost) {
                bestCost = cost;
                best = e;
            }
        }
        if (best == null) {
            best = exclude;
        }
        if (best != null) {
            best.addCall(call);
            SimLog.log("Диспетчер: %s → лифт %d (оценка %.1f)", call, best.id(), bestCost == Double.MAX_VALUE ? -1 : bestCost);
            building.signalWork();
        }
    }

    double estimateCost(Elevator e, HallCall call) {
        int f = call.floor();
        int c = e.floor();
        Direction dir = e.direction();
        Set<Integer> stops = e.stopFloors();
        double travel;

        if (stops.isEmpty() || dir == Direction.IDLE) {
            travel = Math.abs(c - f);
        } else if (dir == Direction.UP) {
            int top = Math.max(Collections.max(stops), c);
            if (call.direction() == Direction.UP && f >= c) {
                travel = f - c;
            } else if (call.direction() == Direction.DOWN && f > top) {
                travel = f - c;
            } else if (call.direction() == Direction.DOWN) {
                travel = (top - c) + (top - f);
            } else {
                int bottom = Math.min(Collections.min(stops), f);
                travel = (top - c) + (top - bottom) + (f - bottom);
            }
        } else {
            int bottom = Math.min(Collections.min(stops), c);
            if (call.direction() == Direction.DOWN && f <= c) {
                travel = c - f;
            } else if (call.direction() == Direction.UP && f < bottom) {
                travel = c - f;
            } else if (call.direction() == Direction.UP) {
                travel = (c - bottom) + (f - bottom);
            } else {
                int top = Math.max(Collections.max(stops), f);
                travel = (c - bottom) + (top - bottom) + (top - f);
            }
        }

        double stopsCost = stops.size() * stopPenaltyFloors;
        double loadCost = 3.0 * e.weightKg() / e.capacityKg();
        return travel + stopsCost + loadCost;
    }
}
