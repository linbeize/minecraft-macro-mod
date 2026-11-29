package de.linbei.macro.compat;

import de.linbei.macro.render.Marker;

import java.util.List;
import java.util.function.Supplier;

/**
 * Minecraft 26.2: through-walls markers are not implemented yet (the Blaze3D API differs from
 * 26.1, which the Skydiao-style renderer targets). Corpses are still detected and listed in chat.
 */
public final class WorldMarkers {
    public static final boolean SUPPORTED = false;

    private WorldMarkers() {}

    public static void register(Supplier<List<Marker>> markers) {}
}
