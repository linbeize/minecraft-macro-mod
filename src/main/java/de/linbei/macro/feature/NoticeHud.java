package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.compat.Compat;
import de.linbei.macro.gui.Draw;
import de.linbei.macro.gui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Rounded pill near the top of the screen that grows and shrinks around the current notice. */
public final class NoticeHud {
    private static final int PAD_X = 10, PAD_Y = 6, LINE = 11;

    private static float shownW, shownH, shown; // animated size and visibility
    private static Notices.Notice last;
    private static long lastFrame;

    private NoticeHud() {}

    static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "notice"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || Compat.screen(mc) instanceof HudEditScreen) return;
            draw(g, mc.font, Notices.current(System.currentTimeMillis()));
        });
    }

    /** Sample for the position editor. */
    public static int[] drawPreview(GuiGraphicsExtractor g, Font font) {
        shown = 1;
        return draw(g, font, new Notices.Notice(Notices.Level.WARNING, Component.translatable("macro_mod.notice.preview"),
                Component.translatable("macro_mod.notice.preview.detail"), 0.7f));
    }

    /** Draws and returns the box {x, y, w, h}; fades out the last notice when there is none. */
    private static int[] draw(GuiGraphicsExtractor g, Font font, Notices.Notice n) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        float ease = 1 - (float) Math.exp(-14 * dt);
        shown += ((n == null ? 0 : 1) - shown) * ease;
        if (n != null) last = n;
        if (last == null || shown < 0.02f) {
            last = null;
            return new int[4];
        }

        int textW = Math.max(font.width(last.title()), last.detail() == null ? 0 : font.width(last.detail()));
        float w = textW + 2 * PAD_X, h = (last.detail() == null ? LINE : 2 * LINE) + 2 * PAD_Y - 2;
        if (shown < 0.1f || shownW == 0) {
            shownW = w * 0.6f;
            shownH = h;
        }
        shownW += (w - shownW) * ease;
        shownH += (h - shownH) * ease;

        float scale = Num.NOTICE_SCALE.get() / 100f;
        float cx = Math.max(w * scale / 2, Math.min(g.guiWidth() - w * scale / 2, g.guiWidth() / 2f + Num.NOTICE_X.get()));
        float y = Math.max(0, Math.min(g.guiHeight() - h * scale, Num.NOTICE_Y.get()));

        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale);
        Draw.round(g, -shownW / 2, 0, shownW, shownH, 9, Draw.alpha(0xE0101418, shown));
        // The text appears once the pill is nearly wide enough for it.
        float textAlpha = shown * Math.max(0, 1 - Math.abs(shownW - w) / 30);
        if (textAlpha > 0.05f) {
            g.text(font, last.title(), -font.width(last.title()) / 2, PAD_Y, Draw.alpha(0xFF000000 | last.level().color, textAlpha), false);
            if (last.detail() != null) {
                g.text(font, last.detail(), -font.width(last.detail()) / 2, PAD_Y + LINE, Draw.alpha(Draw.TEXT, textAlpha), false);
            }
        }
        if (last.progress() >= 0) {
            float barW = (shownW - 18) * Math.min(1, last.progress());
            if (barW > 1) Draw.round(g, -(shownW - 18) / 2, shownH - 2.5f, barW, 1.5f, 0.75f, Draw.alpha(0xFF000000 | last.level().color, shown));
        }
        g.pose().popMatrix();
        return new int[]{Math.round(cx - w * scale / 2), Math.round(y), Math.round(w * scale), Math.round(h * scale)};
    }
}
