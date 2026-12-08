package de.linbei.macro;

import org.junit.jupiter.api.Test;

import static de.linbei.macro.SprintHud.Anchor.*;
import static org.junit.jupiter.api.Assertions.*;

class SprintHudTest {
    private static final int SW = 480, SH = 270;

    @Test
    void anchorsMeasureFromTheirOwnCorner() {
        assertArrayEquals(new int[]{10, 20}, SprintHud.topLeft(TOP_LEFT, 10, 20, 50, 30, SW, SH));
        assertArrayEquals(new int[]{SW - 10 - 50, 20}, SprintHud.topLeft(TOP_RIGHT, 10, 20, 50, 30, SW, SH));
        assertArrayEquals(new int[]{10, SH - 20 - 30}, SprintHud.topLeft(BOTTOM_LEFT, 10, 20, 50, 30, SW, SH));
        assertArrayEquals(new int[]{SW - 10 - 50, SH - 20 - 30}, SprintHud.topLeft(BOTTOM_RIGHT, 10, 20, 50, 30, SW, SH));
    }

    @Test
    void boxAlwaysStaysOnScreen() {
        assertArrayEquals(new int[]{0, 0}, SprintHud.topLeft(TOP_LEFT, -30, -5, 50, 30, SW, SH));
        assertArrayEquals(new int[]{SW - 50, SH - 30}, SprintHud.topLeft(TOP_LEFT, 9999, 9999, 50, 30, SW, SH));
        assertArrayEquals(new int[]{0, 0}, SprintHud.topLeft(TOP_RIGHT, 0, 0, 9999, 9999, SW, SH)); // bigger than the screen
    }

    @Test
    void draggingPicksTheNearestCornerAndKeepsThePosition() {
        // (x, y) -> placement -> back to (x, y), for a spot in each quadrant.
        int[][] spots = {{12, 30}, {400, 25}, {20, 220}, {410, 230}};
        SprintHud.Anchor[] expected = {TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT};
        for (int i = 0; i < spots.length; i++) {
            SprintHud.Placement p = SprintHud.placementFor(spots[i][0], spots[i][1], 50, 30, SW, SH);
            assertEquals(expected[i], p.anchor());
            assertArrayEquals(spots[i], SprintHud.topLeft(p.anchor(), p.offX(), p.offY(), 50, 30, SW, SH));
        }
    }

    @Test
    void anchorOffsetsStayAttachedWhenTheWindowIsResized() {
        SprintHud.Placement p = SprintHud.placementFor(SW - 60, 10, 50, 30, SW, SH); // 10 px from the right edge
        assertEquals(TOP_RIGHT, p.anchor());
        assertEquals(10, p.offX());
        assertArrayEquals(new int[]{640 - 10 - 50, 10}, SprintHud.topLeft(p.anchor(), p.offX(), p.offY(), 50, 30, 640, 360));
    }

    @Test
    void parsesAnchorNames() {
        assertEquals(BOTTOM_RIGHT, SprintHud.Anchor.parse("bottom_right", TOP_LEFT));
        assertEquals(TOP_LEFT, SprintHud.Anchor.parse("nonsense", TOP_LEFT));
        assertEquals(TOP_RIGHT, SprintHud.Anchor.parse("", TOP_RIGHT));
    }

    // ---- which statuses show (matches the original mod's bytecode)

    private static java.util.List<SprintHud.Entry> show(int style, boolean sprintKey, boolean sneakKey, boolean swimPose) {
        return SprintHud.entries(style, true, true, true, sprintKey, sneakKey, swimPose, true, false);
    }

    @Test
    void sprintAndSneakShowWhileTheirKeysAreDown() {
        assertEquals(java.util.List.of(), show(SprintHud.STYLE_FULL, false, false, false));
        assertEquals(java.util.List.of(new SprintHud.Entry("sprint", true)), show(SprintHud.STYLE_FULL, true, false, false));
        assertEquals(java.util.List.of(new SprintHud.Entry("shift", false)), show(SprintHud.STYLE_SHORT, false, true, false));
        assertEquals(2, show(SprintHud.STYLE_ICON, true, true, false).size());
    }

    @Test
    void swimmingOnlyCountsInShortAndIconStyles() {
        // Verbose: swimming alone shows nothing, and never turns the text into "swimming".
        assertEquals(java.util.List.of(), show(SprintHud.STYLE_FULL, false, false, true));
        assertEquals("sprint", show(SprintHud.STYLE_FULL, true, false, true).get(0).kind());
        // Short / icon: swimming alone shows "swim", and replaces "sprint" while sprinting.
        assertEquals("swim", show(SprintHud.STYLE_SHORT, false, false, true).get(0).kind());
        assertEquals("swim", show(SprintHud.STYLE_ICON, true, false, true).get(0).kind());
    }

    @Test
    void switchesTurnPartsOff() {
        assertEquals(java.util.List.of(), SprintHud.entries(SprintHud.STYLE_SHORT, false, true, false, true, false, true, true, true));
        assertEquals(java.util.List.of(new SprintHud.Entry("shift", true)),
                SprintHud.entries(SprintHud.STYLE_SHORT, false, true, false, true, true, true, true, true));
    }
}
