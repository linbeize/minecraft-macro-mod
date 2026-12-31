package de.linbei.macro.feature;

import de.linbei.macro.compat.Compat;
import de.linbei.macro.gui.Draw;
import de.linbei.macro.gui.HudEditScreen;
import de.linbei.macro.gui.Overlays;
import de.linbei.macro.online.PingMeter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small box with the server TPS and the real ping. */
public final class StatsHud {
    private record Part(String label, String value, int color) {}

    private static final int H = 13;
    private static final int GAP = 8;

    private StatsHud() {}

    static void register() {
        Overlays.addAlways("stats", (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.hasSingleplayerServer() || Compat.screen(mc) instanceof HudEditScreen) return;
            draw(g, mc.font, parts(Feature.HUD_TPS.on(), Feature.HUD_PING.on()));
        });
    }

    private static List<Part> parts(boolean showTps, boolean showPing) {
        List<Part> parts = new ArrayList<>();
        if (showTps) {
            double tps = Features.tps();
            parts.add(new Part("TPS ", tps < 0 ? "--" : String.format(Locale.ROOT, "%.1f", tps),
                    tps < 0 ? Draw.DIM : tps >= 18 ? Draw.GOOD : tps >= 14 ? Draw.WARN : Draw.DANGER));
        }
        if (showPing) {
            int ping = PingMeter.current();
            parts.add(new Part("Ping ", ping < 0 ? "--" : ping + "ms",
                    ping < 0 ? Draw.DIM : ping < 150 ? Draw.GOOD : ping < 300 ? Draw.WARN : Draw.DANGER));
        }
        return parts;
    }

    /** Position editor: what is switched on, or both while everything is off. */
    public static int[] drawPreview(GuiGraphicsExtractor g, Minecraft mc) {
        boolean tps = Feature.HUD_TPS.on(), ping = Feature.HUD_PING.on();
        return draw(g, mc.font, parts(tps || !ping, ping || !tps));
    }

    private static int[] draw(GuiGraphicsExtractor g, Font font, List<Part> parts) {
        if (parts.isEmpty()) return new int[4];
        int w = 10 + GAP * (parts.size() - 1);
        for (Part p : parts) w += font.width(p.label) + font.width(p.value);
        float scale = Num.STATS_SCALE.get() / 100f;
        int boxW = Math.round(w * scale), boxH = Math.round(H * scale);
        int x = Num.STATS_RIGHT.get() == 1 ? g.guiWidth() - Num.STATS_X.get() - boxW : Num.STATS_X.get();
        x = Math.max(0, Math.min(x, g.guiWidth() - boxW));
        int y = Math.max(0, Math.min(Num.STATS_Y.get(), g.guiHeight() - boxH));

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        Draw.round(g, 0, 0, w, H, 4, 0x90101418);
        int tx = 5;
        for (Part p : parts) {
            g.text(font, p.label, tx, 3, Draw.TEXT, false);
            tx += font.width(p.label);
            g.text(font, p.value, tx, 3, p.color, false);
            tx += font.width(p.value) + GAP;
        }
        g.pose().popMatrix();
        return new int[]{x, y, boxW, boxH};
    }
}
