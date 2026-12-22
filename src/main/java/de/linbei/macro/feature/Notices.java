package de.linbei.macro.feature;

import de.linbei.macro.gui.Draw;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Everything that currently wants the notice pill; only the most important one is shown. */
public final class Notices {
    public enum Level {
        BACKGROUND(Draw.DIM), COMMON(Draw.ACCENT), WARNING(Draw.WARN), EMERGENCY(Draw.DANGER);

        final int color;

        Level(int color) {
            this.color = color;
        }
    }

    /** {@code detail} may be null; {@code progress} is 0 to 1 for the bar at the bottom, or -1 for none. */
    public record Notice(Level level, Component title, Component detail, float progress) {}

    /** Something that decides every frame whether it has a notice (null = nothing). */
    interface Source {
        Notice current(long now);
    }

    private record Posted(Notice notice, long from, long until) {}

    private static final List<Source> sources = new ArrayList<>();
    private static final Map<String, Posted> posted = new LinkedHashMap<>();

    private Notices() {}

    static void addSource(Source s) {
        sources.add(s);
    }

    /** Shows a notice for a while; posting the same id again replaces it. */
    static void post(String id, Level level, long durationMs, Component title, Component detail) {
        long now = System.currentTimeMillis();
        posted.remove(id); // re-insert, so the newest one is last
        posted.put(id, new Posted(new Notice(level, title, detail, -1), now, now + durationMs));
    }

    static void clear() {
        posted.clear();
    }

    /** The most important notice now; among equals the newest posted one. */
    public static Notice current(long now) {
        posted.values().removeIf(p -> now >= p.until);
        Notice best = null;
        for (Source s : sources) {
            Notice n = s.current(now);
            if (n != null && (best == null || n.level.compareTo(best.level) > 0)) best = n;
        }
        for (Posted p : posted.values()) {
            if (best == null || p.notice.level.compareTo(best.level) >= 0) {
                best = new Notice(p.notice.level, p.notice.title, p.notice.detail, (p.until - now) / (float) (p.until - p.from));
            }
        }
        return best;
    }
}
