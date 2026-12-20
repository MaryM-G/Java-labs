package elevators.model;

public final class Passenger {
    private final int id;
    private final int weightKg;
    private final int originFloor;
    private final int targetFloor;
    private final long requestTimeMs;

    private long boardTimeMs = -1;
    private long deliveredTimeMs = -1;
    private int elevatorId = -1;

    public Passenger(int id, int weightKg, int originFloor, int targetFloor, long requestTimeMs) {
        this.id = id;
        this.weightKg = weightKg;
        this.originFloor = originFloor;
        this.targetFloor = targetFloor;
        this.requestTimeMs = requestTimeMs;
    }

    public int id() { return id; }
    public int weightKg() { return weightKg; }
    public int originFloor() { return originFloor; }
    public int targetFloor() { return targetFloor; }
    public long requestTimeMs() { return requestTimeMs; }
    public long boardTimeMs() { return boardTimeMs; }
    public long deliveredTimeMs() { return deliveredTimeMs; }
    public int elevatorId() { return elevatorId; }

    public Direction direction() {
        return Direction.between(originFloor, targetFloor);
    }

    public void markBoarded(long timeMs, int elevatorId) {
        this.boardTimeMs = timeMs;
        this.elevatorId = elevatorId;
    }

    public void markDelivered(long timeMs) {
        this.deliveredTimeMs = timeMs;
    }

    public long waitTimeMs() {
        if (boardTimeMs < 0) return -1;
        return boardTimeMs - requestTimeMs;
    }

    public long travelTimeMs() {
        if (boardTimeMs < 0 || deliveredTimeMs < 0) return -1;
        return deliveredTimeMs - boardTimeMs;
    }

    @Override
    public String toString() {
        return "Пассажир #" + id + " (" + weightKg + " кг): " + originFloor + " → " + targetFloor;
    }
}