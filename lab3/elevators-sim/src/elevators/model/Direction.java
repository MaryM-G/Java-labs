package elevators.model;

public enum Direction {
    UP, DOWN, IDLE;

    public int delta() {
        return switch (this) {
            case UP -> 1;
            case DOWN -> -1;
            case IDLE -> 0;
        };
    }

    public String title() {
        return switch (this) {
            case UP -> "вверх";
            case DOWN -> "вниз";
            case IDLE -> "ожидание";
        };
    }

    public static Direction between(int from, int to) {
        if (to > from) return UP;
        if (to < from) return DOWN;
        return IDLE;
    }
}