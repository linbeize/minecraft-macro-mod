package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;

import java.util.Locale;

/** Whole-number options, kept in settings.properties as {@code number.<id>}. */
public enum Num {
    /** Centre of the notice, in GUI pixels left (-) or right (+) of the middle of the screen. */
    NOTICE_X(0, -4000, 4000, 1),
    NOTICE_Y(36, 0, 4000, 1),
    NOTICE_SCALE(100, 50, 200, 10),
    /** Corner-relative position of the active feature list; -1 = automatic (below the effect icons). */
    LIST_X(2, 0, 4000, 1),
    LIST_Y(-1, -1, 4000, 1),
    LIST_RIGHT(1, 0, 1, 1),
    LIST_SCALE(100, 50, 200, 10),
    /** TPS and ping box: distance from the left or right edge. */
    STATS_X(2, 0, 4000, 1),
    STATS_Y(22, 0, 4000, 1),
    STATS_RIGHT(0, 0, 1, 1),
    STATS_SCALE(100, 50, 200, 10),
    TOOLTIP_WHEEL_STEP(10, 1, 50, 1),
    TOOLTIP_KEY_STEP(5, 1, 50, 1),
    /** Percent of the remaining way per frame (at 60 FPS); 100 = no animation. */
    TOOLTIP_SMOOTHNESS(25, 5, 100, 5),
    BEAM_RED(85, 0, 255, 5),
    BEAM_GREEN(190, 0, 255, 5),
    BEAM_BLUE(245, 0, 255, 5),
    BEAM_WIDTH(4, 1, 12, 1),
    /** Ticks. */
    BEAM_DURATION(40, 5, 100, 5);

    public final int def;
    public final int min;
    public final int max;
    public final int step;

    Num(int def, int min, int max, int step) {
        this.def = def;
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String titleKey() {
        return "macro_mod.number." + id();
    }

    public int clamp(int v) {
        return Math.max(min, Math.min(max, v));
    }

    public int get() {
        return MacroModClient.settings().number(this);
    }

    /** Changes the value without writing the file (while dragging). */
    public void setLive(int v) {
        MacroModClient.settings().numbers.put(this, clamp(v));
    }

    public void set(int v) {
        setLive(v);
        MacroSettings.save(MacroModClient.settings());
    }
}
