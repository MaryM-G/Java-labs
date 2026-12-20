package elevators.util;

import java.util.concurrent.atomic.AtomicLong;

public final class SimLog {
    private static final long START_MS = System.currentTimeMillis();
    private static final AtomicLong LAST_TIME = new AtomicLong(START_MS);
    private static final Object LOCK = new Object();
    private static boolean verbose = true;

    private SimLog() {}

    public static void setVerbose(boolean v) {
        verbose = v;
    }

    public static long nowMs() {
        return System.currentTimeMillis() - START_MS;
    }

    public static void log(String format, Object... args) {
        if (!verbose) return;
        long t = nowMs();
        LAST_TIME.set(t);
        String msg = args.length == 0 ? format : String.format(format, args);
        synchronized (LOCK) {
            System.out.printf("[%6d мс] %s%n", t, msg);
        }
    }
}