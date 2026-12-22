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
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;

/** Short list of the helpers that are running, with their state (countdowns, on/off). */
public final class ActiveList {
    record Row(Component name, Component value, int color) {}

    private static final int ROW_H = 13;

    private ActiveList() {}

    static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "active_list"), (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !Feature.ACTIVE_LIST.on() || Compat.screen(mc) instanceof HudEditScreen) return;
            draw(g, mc, rows(mc));
        });
    }

    private static List<Row> rows(Minecraft mc) {
        List<Row> rows = new ArrayList<>();
        Features.addRows(mc, rows);
        // Longest first, like a staircase along the edge of the screen.
        rows.sort((a, b) -> width(mc.font, b) - width(mc.font, a));
        return rows;
    }

    private static int width(Font font, Row r) {
        return font.width(r.name) + (r.value == null ? 0 : 4 + font.width(r.value)) + 10;
    }

    /** Position editor: what is active now, or samples. */
    public static int[] drawPreview(GuiGraphicsExtractor g, Minecraft mc) {
        List<Row> rows = rows(mc);
        if (rows.isEmpty()) {
            rows = List.of(new Row(Component.translatable(Feature.AUTO_TIP.titleKey()), Component.literal("9m 41s"), Draw.ACCENT),
                    new Row(Component.translatable("macro_mod.list.day"), Component.literal("128"), Draw.ACCENT));
        }
        return draw(g, mc, rows);
    }

    private static int[] draw(GuiGraphicsExtractor g, Minecraft mc, List<Row> rows) {
        if (rows.isEmpty()) return new int[4];
        Font font = mc.font;
        float scale = Num.LIST_SCALE.get() / 100f;
        int maxW = rows.stream().mapToInt(r -> width(font, r)).max().orElse(0);
        int boxW = Math.round(maxW * scale), boxH = Math.round((rows.size() * (ROW_H + 1) - 1) * scale);
        boolean right = Num.LIST_RIGHT.get() == 1;
        int y = Num.LIST_Y.get() < 0 ? belowEffects(mc, right) : Num.LIST_Y.get();
        int x = right ? g.guiWidth() - Num.LIST_X.get() - boxW : Num.LIST_X.get();
        x = Math.max(0, Math.min(x, g.guiWidth() - boxW));
        y = Math.max(0, Math.min(y, g.guiHeight() - boxH));

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        int ry = 0;
        for (Row r : rows) {
            int w = width(font, r), rx = right ? maxW - w : 0;
            Draw.round(g, rx, ry, w, ROW_H, 4, 0x90101418);
            g.text(font, r.name, rx + 5, ry + 3, Draw.TEXT, false);
            if (r.value != null) g.text(font, r.value, rx + w - 5 - font.width(r.value), ry + 3, r.color, false);
            ry += ROW_H + 1;
        }
        g.pose().popMatrix();
        return new int[]{x, y, boxW, boxH};
    }

    /** Vanilla draws effect icons in two rows (good, bad) in the top right corner. */
    private static int belowEffects(Minecraft mc, boolean right) {
        if (!right || mc.player == null) return 2;
        int y = 2;
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (e.showIcon()) y = Math.max(y, e.getEffect().value().isBeneficial() ? 27 : 53);
        }
        return y;
    }
}
