package de.linbei.macro.feature;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Puts single particles together to beams: a row of points on a line, half a block apart. */
final class BeamTracker {
    static final int MIN_POINTS = 6;
    private static final double MAX_GAP = 0.6;
    private static final int MAX_BEAMS = 64;

    static final class Beam {
        final long since;
        private final List<Vec3> points = new ArrayList<>();
        private long updated;

        Beam(Vec3 first, long tick) {
            points.add(first);
            since = updated = tick;
        }

        Vec3 from() { return points.getFirst(); }
        Vec3 to() { return points.getLast(); }
        boolean complete() { return points.size() >= MIN_POINTS; }

        private boolean continues(Vec3 p, long tick) {
            if (tick - updated > 1 || p.distanceToSqr(to()) > MAX_GAP * MAX_GAP) return false;
            return points.size() < 2 || to().subtract(from()).normalize().dot(p.subtract(to()).normalize()) > 0.99;
        }
    }

    private final List<Beam> beams = new ArrayList<>();

    void add(Vec3 p, long tick) {
        for (Beam b : beams) if (b.points.contains(p)) return; // every beam is sent twice
        for (Beam b : beams) {
            if (b.continues(p, tick)) {
                b.points.add(p);
                b.updated = tick;
                return;
            }
        }
        if (beams.size() >= MAX_BEAMS) beams.removeFirst();
        beams.add(new Beam(p, tick));
    }

    void removeOlderThan(long tick) {
        beams.removeIf(b -> b.since < tick);
    }

    void clear() {
        beams.clear();
    }

    List<Beam> beams() {
        return beams;
    }
}
