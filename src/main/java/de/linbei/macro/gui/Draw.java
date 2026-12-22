package de.linbei.macro.gui;

import de.linbei.macro.MacroModClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;

/** Small drawing helpers and the colours shared by the settings screens and HUD elements. */
public final class Draw {
    public static final int ACCENT = 0xFF53BCF5;
    public static final int TEXT = 0xFFE8EEF4;
    public static final int DIM = 0xFF8C99A8;
    public static final int FAINT = 0xFF5B6674;
    public static final int WARN = 0xFFFFC24D;
    public static final int DANGER = 0xFFFF6B6B;
    public static final int GOOD = 0xFF6BE08A;

    private static final int[] RADII = {8, 16, 32};
    private static final Identifier[] SPRITES = {sprite("round8"), sprite("round16"), sprite("round32")};

    private Draw() {}

    private static Identifier sprite(String name) {
        return Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, name);
    }

    /** Filled rectangle with smooth round corners. */
    public static void round(GuiGraphicsExtractor g, float x, float y, float w, float h, float radius, int argb) {
        if (w <= 0 || h <= 0 || argb >>> 24 == 0) return;
        float r = Math.min(radius, Math.min(w, h) / 2);
        // The texture whose corner is closest to the size on screen, so it is sampled about 1:1.
        double screenRadius = r * Minecraft.getInstance().getWindow().getGuiScale();
        int i = screenRadius > 22 ? 2 : screenRadius > 11 ? 1 : 0;
        float k = r / RADII[i];
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(k);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITES[i], 0, 0, Math.round(w / k), Math.round(h / k), argb);
        g.pose().popMatrix();
    }

    /** Text cut to a width, with "…" when something is missing. */
    public static String fit(Font font, FormattedText text, int width) {
        String s = text.getString();
        if (font.width(s) <= width) return s;
        return font.plainSubstrByWidth(s, Math.max(0, width - font.width("…"))) + "…";
    }

    public static void centered(GuiGraphicsExtractor g, Font font, Component c, int cx, int y, int color) {
        g.text(font, c, cx - font.width(c) / 2, y, color, false);
    }

    public static int alpha(int argb, float a) {
        return argb & 0xFFFFFF | Math.round((argb >>> 24) * Math.max(0, Math.min(1, a))) << 24;
    }

    /** Blend of two colours, t from 0 to 1. */
    public static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int ca = a >>> shift & 0xFF, cb = b >>> shift & 0xFF;
            out |= Math.round(ca + (cb - ca) * t) << shift;
        }
        return out;
    }
}
