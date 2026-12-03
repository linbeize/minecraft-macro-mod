package de.linbei.macro.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Minecraft 26.1: screen lives on Minecraft itself; key codes are GLFW codes. */
public final class Compat {
    /** Old settings.properties stored GLFW key codes; only meaningful while the game uses GLFW codes. */
    public static final boolean LEGACY_GLFW_KEYCODES = true;

    private Compat() {}

    public static Screen screen(Minecraft mc) {
        return mc.screen;
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        mc.setScreen(screen);
    }

    /** The chat component (on Gui in 26.1, on Gui.hud from 26.2). */
    public static net.minecraft.client.gui.components.ChatComponent chat(Minecraft mc) {
        return mc.gui.getChat();
    }

    public static int guiTicks(Minecraft mc) {
        return mc.gui.getGuiTicks();
    }
}
