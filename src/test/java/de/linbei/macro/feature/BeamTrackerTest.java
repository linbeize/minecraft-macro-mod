package de.linbei.macro.feature;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BeamTrackerTest {
    private static final Vec3 A = new Vec3(10, 70, 10), B = new Vec3(10, 71, 30);
    private static final Vec3 STEP_A = new Vec3(3, 1, 2).normalize().scale(0.5), STEP_B = new Vec3(-1, 0, 4).normalize().scale(0.5);

    @Test
    void twoBeamsAtOnceSentTwice() {
        BeamTracker t = new BeamTracker();
        for (int repeat = 0; repeat < 2; repeat++) {
            for (int i = 0; i < 20; i++) {
                t.add(A.add(STEP_A.scale(i)), 5 + repeat);
                t.add(B.add(STEP_B.scale(i)), 5 + repeat);
            }
        }
        assertEquals(2, t.beams().size());
        assertTrue(t.beams().stream().allMatch(BeamTracker.Beam::complete));
        assertEquals(A, t.beams().get(0).from());
        assertEquals(B.add(STEP_B.scale(19)), t.beams().get(1).to());
        t.removeOlderThan(6);
        assertTrue(t.beams().isEmpty());
    }

    @Test
    void scatteredParticlesAreNoBeam() {
        BeamTracker t = new BeamTracker();
        for (int i = 0; i < 12; i++) t.add(A.add(Math.sin(i * 2.1) * 0.5, Math.cos(i * 1.7) * 0.5, Math.sin(i) * 0.5), 1);
        assertTrue(t.beams().stream().noneMatch(BeamTracker.Beam::complete));
    }
}
