package elevators.model;

import java.util.Objects;

public final class HallCall {
    private final int floor;
    private final Direction direction;

    public HallCall(int floor, Direction direction) {
        this.floor = floor;
        this.direction = direction;
    }

    public int floor() { return floor; }
    public Direction direction() { return direction; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof HallCall other)) return false;
        return floor == other.floor && direction == other.direction;
    }

    @Override
    public int hashCode() {
        return Objects.hash(floor, direction);
    }

    @Override
    public String toString() {
        return "этаж " + floor + " (" + direction.title() + ")";
    }
}