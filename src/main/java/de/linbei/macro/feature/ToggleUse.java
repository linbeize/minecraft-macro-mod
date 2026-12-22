package de.linbei.macro.feature;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.util.Set;

/** Makes the use key a toggle while holding items that need it held down for a long time. */
public final class ToggleUse {
    private static final Set<String> ITEMS = Set.of("TRIBAL_SPEAR", "HYDRO_CAN_1000", "HYDRO_CAN_TURBO_2000",
            "HYDRO_CAN_ULTRA_3000", "AQUAMASTER_HYDROMAX", "FROZEN_WATER_PUNGI", "TIME_GUN");
    private static boolean forced;

    private ToggleUse() {}

    /** Asked by the key mapping itself: should this key toggle now, whatever the vanilla option says? */
    public static boolean forces(KeyMapping key) {
        Minecraft mc = Minecraft.getInstance();
        return forced && mc != null && mc.options != null && key == mc.options.keyUse;
    }

    static boolean forced() {
        return forced;
    }

    static void tick(Minecraft mc) {
        boolean now = Feature.FORCE_TOGGLE_USE.on() && mc.player != null
                && ITEMS.contains(SkyblockItems.id(mc.player.getMainHandItem()));
        if (forced && !now) {
            forced = false;
            // Switched to another item while toggled on: let go of the key.
            if (!mc.options.toggleUse().get()) mc.options.keyUse.setDown(false);
        }
        forced = now;
    }
}
