package de.linbei.macro.feature;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExperimentsTest {
    private static final String[] COLORS = {"red", "blue", "lime"};
    private final Experiments.Cell[] menu = new Experiments.Cell[54];

    private void status(String s) {
        menu[49] = new Experiments.Cell(s, "clock", false);
    }

    private void tick(Experiments e) {
        e.tick(i -> menu[i]);
    }

    // ---- Chronomatron: three columns (slots 20, 21, 22 and the two rows around them)

    private void lights(String color) {
        Arrays.fill(menu, new Experiments.Cell("", "black", false));
        status("");
        for (int row = 1; row <= 3; row++) {
            for (int c = 0; c < 3; c++) menu[row * 9 + 2 + c] = new Experiments.Cell(COLORS[c], COLORS[c], COLORS[c].equals(color));
        }
    }

    private void phase(Experiments e, String status, String lit) {
        lights(lit);
        status(status);
        tick(e);
    }

    private void play(Experiments e, String... notes) {
        for (String n : notes) {
            phase(e, "Remember the pattern!", n);
            phase(e, "Remember the pattern!", n);
            phase(e, "Remember the pattern!", null);
        }
    }

    private String next(Experiments e) {
        for (int i = 20; i <= 22; i++) if (e.turn(i) == 0) return menu[i].color();
        return null;
    }

    private void solve(Experiments e, String... notes) {
        phase(e, "Timer: 10s", null);
        for (String n : notes) {
            assertEquals(n, next(e));
            int slot = 20 + List.of(COLORS).indexOf(n);
            e.clicked(slot);
            // The clicked note lights up; that must not be learned.
            phase(e, "Timer: 9s", n);
            phase(e, "Timer: 9s", null);
        }
        assertNull(next(e));
    }

    @Test
    void chronomatronRounds() {
        Experiments e = Experiments.forTitle("Chronomatron (Supreme)");
        play(e, "red");
        assertNull(next(e)); // nothing is marked while it plays
        solve(e, "red");
        play(e, "red", "red");
        solve(e, "red", "red");
        play(e, "red", "red", "blue");
        solve(e, "red", "red", "blue");
    }

    @Test
    void chronomatronIgnoresTheLastClickStillLitInTheNextRound() {
        Experiments e = Experiments.forTitle("Chronomatron (High)");
        play(e, "red");
        solve(e, "red");
        phase(e, "Remember the pattern!", "red");
        phase(e, "Remember the pattern!", null);
        play(e, "red", "lime");
        solve(e, "red", "lime");
    }

    @Test
    void chronomatronLastNoteTogetherWithTheTimer() {
        Experiments e = Experiments.forTitle("Chronomatron (High)");
        phase(e, "Remember the pattern!", null);
        phase(e, "Timer: 10s", "blue");
        solve(e, "blue");
    }

    @Test
    void chronomatronWrongClickDoesNotCount() {
        Experiments e = Experiments.forTitle("Chronomatron (High)");
        play(e, "red", "blue");
        phase(e, "Timer: 10s", null);
        e.clicked(22);
        assertEquals("red", next(e));
        assertEquals(1, e.turn(21));
        assertEquals(0, e.turn(11)); // the whole column counts
    }

    // ---- Ultrasequencer

    @Test
    void ultrasequencer() {
        Experiments e = Experiments.forTitle("Ultrasequencer (Metaphysical)");
        Arrays.fill(menu, new Experiments.Cell("", "black", false));
        List<Integer> slots = new ArrayList<>(List.of(30, 12, 44, 9));
        for (int i = 0; i < 4; i++) menu[slots.get(i)] = new Experiments.Cell(String.valueOf(i + 1), "x", false);
        status("Remember the pattern!");
        tick(e);
        assertEquals(-1, e.turn(30));
        for (int s : slots) menu[s] = new Experiments.Cell("?", "x", false);
        tick(e); // hidden a moment before the timer starts
        status("Timer: 20s");
        tick(e);
        assertEquals(0, e.turn(30));
        assertEquals(3, e.turn(9));
        for (int s : slots) {
            assertEquals(0, e.turn(s));
            e.clicked(s);
        }
        for (int s : slots) assertEquals(-1, e.turn(s));
    }

    @Test
    void otherMenus() {
        assertNull(Experiments.forTitle("Chronomatron ➜ Stakes"));
        assertNull(Experiments.forTitle("Superpairs (High)"));
        assertNull(Experiments.forTitle("Chest"));
    }

    @Test
    void colors() {
        assertEquals("light_blue", ExperimentHelper.color("light_blue_stained_glass"));
        assertEquals("light_blue", ExperimentHelper.color("light_blue_terracotta"));
        assertEquals("light_blue", ExperimentHelper.color("light_blue_stained_glass_pane"));
        assertEquals("clock", ExperimentHelper.color("clock"));
    }
}
