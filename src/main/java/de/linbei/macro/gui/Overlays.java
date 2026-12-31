package de.linbei.macro.gui;

import de.linbei.macro.MacroModClient;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** Registers what the mod draws on the HUD. */
public final class Overlays {
    private Overlays() {}

    /** On top of the vanilla HUD, but not while the player list (Tab) is shown: it would cover it. */
    public static void add(String id, HudElement element) {
        addAlways(id, (graphics, delta) -> {
            if (!playerListShown(Minecraft.getInstance())) element.extractRenderState(graphics, delta);
        });
    }

    /** Also while the player list is shown. */
    public static void addAlways(String id, HudElement element) {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, id), element);
    }

    /** Same rule as vanilla: alone in singleplayer the key shows nothing. */
    private static boolean playerListShown(Minecraft mc) {
        return mc.options.keyPlayerList.isDown() && mc.player != null
                && (!mc.isLocalServer() || mc.player.connection.getListedOnlinePlayers().size() > 1);
    }
}
