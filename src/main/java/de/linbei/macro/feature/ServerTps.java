package de.linbei.macro.feature;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Server tick rate. Hypixel sends one ping packet per tick, so there the ticks are counted; other
 * servers only have the time packets, which a healthy server sends every 20 ticks.
 * (The game time inside the time packet is useless: Hypixel lets it run at other speeds.)
 */
public final class ServerTps {
    private static final int KEEP = 4;
    private static final long SILENCE_MS = 2_500;
    private static final long TICK_WINDOW_MS = 10_000;
    private static final long MIN_TICK_SPAN_MS = 2_000;

    private final Deque<Long> arrivals = new ArrayDeque<>();
    private final Deque<Long> ticks = new ArrayDeque<>();

    static final ServerTps INSTANCE = new ServerTps();

    /** Called for every time packet (network thread). */
    public static void onTimePacket() {
        INSTANCE.arrived(now());
    }

    /** Called for every ping packet (network thread). */
    public static void onPingPacket() {
        INSTANCE.ticked(now());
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

    synchronized void ticked(long ms) {
        ticks.addLast(ms);
        while (ms - ticks.getFirst() > TICK_WINDOW_MS) ticks.removeFirst();
    }

    /** From the counted ticks of the last ten seconds; -1 while there are too few. Hypixel only. */
    synchronized double tickTps(long now) {
        while (!ticks.isEmpty() && now - ticks.getFirst() > TICK_WINDOW_MS) ticks.removeFirst();
        if (ticks.size() < 2) return -1;
        // Up to the last tick, unless the server has gone quiet: then the pause counts as well.
        long end = now - ticks.getLast() > 500 ? now : ticks.getLast();
        long span = end - ticks.getFirst();
        return span < MIN_TICK_SPAN_MS ? -1 : Math.min(20, 1_000.0 * (ticks.size() - 1) / span);
    }

    synchronized void reset() {
        arrivals.clear();
        ticks.clear();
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
