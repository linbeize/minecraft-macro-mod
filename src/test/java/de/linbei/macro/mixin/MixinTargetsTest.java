package de.linbei.macro.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Mixin targets are only checked when the game starts; this catches a renamed method at build
 * time for every Minecraft version CI builds.
 */
class MixinTargetsTest {
    @Test
    void glowTargetsExist() throws Exception {
        assertEquals(boolean.class, Minecraft.class.getMethod("shouldEntityAppearGlowing", Entity.class).getReturnType());
        assertEquals(int.class, Entity.class.getMethod("getTeamColor").getReturnType());
    }

    @Test
    void turnTargetExists() throws Exception {
        assertNotNull(Entity.class.getMethod("turn", double.class, double.class));
    }
}
