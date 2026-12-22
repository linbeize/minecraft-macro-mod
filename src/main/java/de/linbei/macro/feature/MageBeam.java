package de.linbei.macro.feature;

import de.linbei.macro.online.Online;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;

/** Draws the beam of dungeon mages as a line of a chosen look instead of firework particles. */
public final class MageBeam {
    private static final int RAINBOW_PARTS = 24;
    private static final double SHEEP_RANGE = 3;

    private static final BeamTracker tracker = new BeamTracker();
    private static long tick;

    private MageBeam() {}

    private static boolean active() {
        return Feature.MAGE_BEAM.on() && Online.inDungeon();
    }

    /** True if the particle should not be shown. Main thread only. */
    public static boolean onParticle(ParticleOptions particle, double x, double y, double z) {
        if (particle.getType() != ParticleTypes.FIREWORK || !active()) return false;
        tracker.add(new Vec3(x, y, z), tick);
        return Feature.MAGE_BEAM_NO_PARTICLES.on();
    }

    /** True if the entity (the mage's Guided Sheep) should not appear. Main thread only. */
    public static boolean hidesEntity(EntityType<?> type, double x, double y, double z) {
        if (type != EntityTypes.SHEEP || !Feature.MAGE_BEAM_NO_SHEEP.on() || !active()) return false;
        var player = Minecraft.getInstance().player;
        return player != null && player.position().distanceToSqr(x, y, z) <= SHEEP_RANGE * SHEEP_RANGE;
    }

    static void clear() {
        tracker.clear();
    }

    /** A sample in front of the player, to try the settings anywhere. */
    public static void preview() {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        tracker.clear();
        Vec3 look = player.getLookAngle();
        Vec3 side = look.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
        Vec3 from = player.getEyePosition().add(look.scale(1.5)).add(side.normalize().scale(0.8)).add(0, -0.4, 0);
        Vec3 step = player.getEyePosition().add(look.scale(16)).subtract(from).normalize().scale(0.5);
        for (int i = 0; i < 30; i++) tracker.add(from.add(step.scale(i)), tick);
    }

    public static int color() {
        return 0xFF000000 | Num.BEAM_RED.get() << 16 | Num.BEAM_GREEN.get() << 8 | Num.BEAM_BLUE.get();
    }

    static void tick() {
        tick++;
        int duration = Num.BEAM_DURATION.get();
        tracker.removeOlderThan(tick - duration);
        for (BeamTracker.Beam b : tracker.beams()) {
            if (!b.complete()) continue;
            float left = Feature.MAGE_BEAM_FADE.raw() ? 1 - (tick - b.since) / (float) (duration + 1) : 1;
            int alpha = Math.round(255 * Mth.clamp(left, 0, 1)) << 24;
            float width = Num.BEAM_WIDTH.get();
            // Runs inside vanilla's per-tick gizmo collection, which shows it until the next tick.
            if (!Feature.MAGE_BEAM_RAINBOW.raw()) {
                Gizmos.line(b.from(), b.to(), alpha | color() & 0xFFFFFF, width);
                continue;
            }
            for (int i = 0; i < RAINBOW_PARTS; i++) {
                float hue = Mth.positiveModulo(i / (float) RAINBOW_PARTS - tick / 40f, 1);
                Gizmos.line(b.from().lerp(b.to(), i / (double) RAINBOW_PARTS), b.from().lerp(b.to(), (i + 1) / (double) RAINBOW_PARTS),
                        alpha | Mth.hsvToRgb(hue, 0.8f, 1) & 0xFFFFFF, width);
            }
        }
    }
}
