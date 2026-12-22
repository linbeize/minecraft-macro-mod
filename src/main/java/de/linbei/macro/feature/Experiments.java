package de.linbei.macro.feature;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntFunction;

/**
 * Memory for the two pattern games of the Experimentation Table. It only watches the menu and the
 * player's own clicks; it never clicks or changes a click. No Minecraft classes, so it can be tested.
 */
final class Experiments {
    static final int STATUS_SLOT = 49;
    private static final int FIRST = 9, LAST = 44;
    /** Rows that light up in Chronomatron. */
    private static final int NOTE_FIRST = 19, NOTE_LAST = 34;
    private static final String REMEMBER = "Remember the pattern!", TIMER = "Timer: ";

    /** What a menu slot shows: name, colour of the item ("red") and whether it glints. */
    record Cell(String name, String color, boolean glint) {}

    private enum Phase { WAIT, REMEMBER, SOLVE }

    private final boolean chronomatron;
    private Phase phase = Phase.WAIT;

    /** Chronomatron: colours in order. Ultrasequencer: slots in order. */
    private List<String> pattern = List.of();
    private final List<String> seen = new ArrayList<>();
    /** The pattern of the round before, if the player finished it. */
    private List<String> finished = List.of();
    /** Colour of each slot, kept because a clicked slot looks empty until the server answers. */
    private final String[] colors = new String[LAST + 1];
    private String lit;
    private int done;

    private Experiments(boolean chronomatron) {
        this.chronomatron = chronomatron;
    }

    /** Null for every other menu, including the menus where a game is chosen. */
    static Experiments forTitle(String title) {
        if (title.startsWith("Chronomatron (")) return new Experiments(true);
        if (title.startsWith("Ultrasequencer (")) return new Experiments(false);
        return null;
    }

    void tick(IntFunction<Cell> menu) {
        String status = menu.apply(STATUS_SLOT).name();
        if (status.equals(REMEMBER)) {
            if (phase != Phase.REMEMBER) {
                finished = phase == Phase.SOLVE && !pattern.isEmpty() && done >= pattern.size() ? pattern : List.of();
                phase = Phase.REMEMBER;
                pattern = List.of();
                seen.clear();
                lit = null;
                done = 0;
            }
            if (chronomatron) {
                for (int i = FIRST; i <= LAST; i++) colors[i] = menu.apply(i).color();
                watchNotes(menu);
            } else {
                readNumbers(menu);
            }
        } else if (status.startsWith(TIMER) && phase != Phase.WAIT) {
            // The last note can light up together with the timer. After the first click it is the
            // player's own notes that light up.
            if (chronomatron && done == 0) {
                watchNotes(menu);
                pattern = resolve(seen, finished);
            }
            phase = Phase.SOLVE;
        }
    }

    private void watchNotes(IntFunction<Cell> menu) {
        String now = null;
        for (int i = NOTE_FIRST; i <= NOTE_LAST && now == null; i++) {
            Cell c = menu.apply(i);
            if (c.glint()) now = c.color();
        }
        if (now != null && !now.equals(lit)) seen.add(now);
        lit = now;
    }

    /**
     * Every round repeats the pattern and adds one note. The note the player clicked last can still be
     * lit when the next round starts; it is recognised by that and dropped.
     */
    static List<String> resolve(List<String> seen, List<String> before) {
        int n = before.size();
        if (n > 0 && seen.size() == n + 2 && seen.subList(1, n + 1).equals(before)) return List.copyOf(seen.subList(1, n + 2));
        return List.copyOf(seen);
    }

    private void readNumbers(IntFunction<Cell> menu) {
        record Number(int value, int slot) {}
        List<Number> found = new ArrayList<>();
        for (int i = FIRST; i <= LAST; i++) {
            String name = menu.apply(i).name();
            if (name.matches("\\d{1,3}")) found.add(new Number(Integer.parseInt(name), i));
        }
        if (found.size() < pattern.size()) return; // already being hidden
        found.sort(Comparator.comparingInt(Number::value));
        pattern = found.stream().map(f -> String.valueOf(f.slot())).toList();
    }

    private String key(int slot) {
        return chronomatron ? colors[slot] : String.valueOf(slot);
    }

    void clicked(int slot) {
        if (phase != Phase.SOLVE || slot < FIRST || slot > LAST) return;
        if (done < pattern.size() && pattern.get(done).equals(key(slot))) done++;
    }

    /** Position of this slot among the clicks still to do: 0 = click now, 1 = after that...; -1 = none. */
    int turn(int slot) {
        if (phase != Phase.SOLVE || slot < FIRST || slot > LAST) return -1;
        int i = pattern.subList(done, pattern.size()).indexOf(key(slot));
        return chronomatron && i > 1 ? -1 : i;
    }

    /** Number of the click that {@link #turn} 0 stands for, starting at 1. */
    int step() {
        return done + 1;
    }
}
