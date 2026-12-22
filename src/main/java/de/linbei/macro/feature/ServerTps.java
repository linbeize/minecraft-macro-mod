package de.linbei.macro.feature;

import java.util.ArrayDeque;
import java.util.Deque;

/** Server tick rate from the time packets, which a healthy server sends every 20 ticks. */
public final class ServerTps {
    private static final int KEEP = 4;
    private static final long SILENCE_MS = 2_500;

    private final Deque<Long> arrivals = new ArrayDeque<>();

    static final ServerTps INSTANCE = new ServerTps();

    /** Called for every time packet (network thread). */
    public static void onTimePacket() {
        INSTANCE.arrived(now());
    }

    static long now() {
        return System.nanoTime() / 1_000_000;
    }

    synchronized void arrived(long ms) {
        // Several packets right after a join (or a /time change) are not a tick rate.
        if (!arrivals.isEmpty() && ms - arrivals.getLast() < 200) return;
        arrivals.addLast(ms);
        while (arrivals.size() > KEEP) arrivals.removeFirst();
    }

    synchronized void reset() {
        arrivals.clear();
    }

    /** Ticks per second (0 to 20), or -1 while there is not enough data. */
    synchronized double tps() {
        if (arrivals.size() < 2) return -1;
        long span = arrivals.getLast() - arrivals.getFirst();
        return Math.min(20, 20_000.0 * (arrivals.size() - 1) / Math.max(1, span));
    }

    /** Milliseconds without a time packet once that is unusually long, else 0. */
    synchronized long silence(long now) {
        if (arrivals.isEmpty()) return 0;
        long quiet = now - arrivals.getLast();
        return quiet > SILENCE_MS ? quiet : 0;
    }
}
