package de.linbei.macro.gui;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.ChEvents;
import de.linbei.macro.ChEventsHud;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import de.linbei.macro.SprintHud;
import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.ActiveList;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.NoticeHud;
import de.linbei.macro.feature.Num;
import de.linbei.macro.feature.StatsHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Drag every HUD element of the mod to its place; the wheel changes the size. */
public final class HudEditScreen extends Screen {
    private abstract static class Item {
        final Component name;
        int[] box = new int[4];

        Item(String key) {
            name = Component.translatable(key);
        }

        abstract int[] draw(HudEditScreen s, GuiGraphicsExtractor g);

        /** Puts the top left corner at (x, y), already inside the screen. */
        abstract void move(int x, int y, int screenW, int screenH);

        void scale(int direction) {}

        abstract void reset();

        abstract boolean on();

        boolean contains(double mx, double my) {
            return box[2] > 0 && mx >= box[0] - 2 && mx < box[0] + box[2] + 2 && my >= box[1] - 2 && my < box[1] + box[3] + 2;
        }
    }

    private static MacroSettings.Settings s() {
        return MacroModClient.settings();
    }

    private final List<Item> items = List.of(
            new Item("macro_mod.hud.events") {
                @Override int[] draw(HudEditScreen s, GuiGraphicsExtractor g) { return ChEventsHud.draw(g, s.font, ChEventsHud.lines()); }
                @Override void move(int x, int y, int sw, int sh) { s().chEventsX = x; s().chEventsY = y; }
                @Override void reset() { s().chEventsX = ChEventsHud.DEFAULT_X; s().chEventsY = ChEventsHud.DEFAULT_Y; }
                @Override boolean on() { return s().chEvents; }
            },
            new Item("macro_mod.hud.sprint") {
                @Override int[] draw(HudEditScreen s, GuiGraphicsExtractor g) { return SprintHud.draw(g, s.minecraft, true); }
                @Override void move(int x, int y, int sw, int sh) { SprintHud.moveTo(s(), x, y, box[2], box[3], sw, sh); }
                @Override void scale(int d) {
                    s().sprintScale = Math.max(SprintHud.MIN_SCALE, Math.min(SprintHud.MAX_SCALE, s().sprintScale + d * 10));
                }
                @Override void reset() { SprintHud.resetPosition(s()); s().sprintScale = 100; }
                @Override boolean on() { return s().sprintHud; }
            },
            new Item("macro_mod.hud.list") {
                @Override int[] draw(HudEditScreen s, GuiGraphicsExtractor g) { return ActiveList.drawPreview(g, s.minecraft); }
                @Override void move(int x, int y, int sw, int sh) {
                    boolean right = x + box[2] / 2 > sw / 2;
                    Num.LIST_RIGHT.setLive(right ? 1 : 0);
                    Num.LIST_X.setLive(right ? sw - x - box[2] : x);
                    Num.LIST_Y.setLive(y);
                }
                @Override void scale(int d) { Num.LIST_SCALE.setLive(Num.LIST_SCALE.get() + d * Num.LIST_SCALE.step); }
                @Override void reset() { restore(Num.LIST_X, Num.LIST_Y, Num.LIST_RIGHT, Num.LIST_SCALE); }
                @Override boolean on() { return Feature.ACTIVE_LIST.on(); }
            },
            new Item("macro_mod.hud.stats") {
                @Override int[] draw(HudEditScreen s, GuiGraphicsExtractor g) { return StatsHud.drawPreview(g, s.minecraft); }
                @Override void move(int x, int y, int sw, int sh) {
                    boolean right = x + box[2] / 2 > sw / 2;
                    Num.STATS_RIGHT.setLive(right ? 1 : 0);
                    Num.STATS_X.setLive(right ? sw - x - box[2] : x);
                    Num.STATS_Y.setLive(y);
                }
                @Override void scale(int d) { Num.STATS_SCALE.setLive(Num.STATS_SCALE.get() + d * Num.STATS_SCALE.step); }
                @Override void reset() { restore(Num.STATS_X, Num.STATS_Y, Num.STATS_RIGHT, Num.STATS_SCALE); }
                @Override boolean on() { return Feature.HUD_TPS.on() || Feature.HUD_PING.on(); }
            },
            new Item("macro_mod.hud.notice") {
                @Override int[] draw(HudEditScreen s, GuiGraphicsExtractor g) { return NoticeHud.drawPreview(g, s.font); }
                @Override void move(int x, int y, int sw, int sh) {
                    int fromMiddle = Math.floorDiv(2 * x + box[2] - sw, 2);
                    Num.NOTICE_X.setLive(Math.abs(fromMiddle) < 6 ? 0 : fromMiddle); // snaps to the middle
                    Num.NOTICE_Y.setLive(y);
                }
                @Override void scale(int d) { Num.NOTICE_SCALE.setLive(Num.NOTICE_SCALE.get() + d * Num.NOTICE_SCALE.step); }
                @Override void reset() { restore(Num.NOTICE_X, Num.NOTICE_Y, Num.NOTICE_SCALE); }
                @Override boolean on() { return true; }
            });

    private final Screen parent;
    private Item dragging;
    private double grabX, grabY;

    public HudEditScreen(Screen parent) {
        super(Component.translatable("macro_mod.hud.title"));
        this.parent = parent;
    }

    private static void restore(Num... nums) {
        for (Num n : nums) n.setLive(n.def);
    }

    @Override
    protected void init() {
        int y = this.height - 28, cx = this.width / 2;
        addRenderableWidget(FlatButton.flat(Component.translatable("macro_mod.hud.reset"), b -> {
            items.forEach(Item::reset);
            MacroSettings.save(s());
        }).bounds(cx - 104, y, 100, 20).build());
        addRenderableWidget(FlatButton.flat(Component.translatable("gui.done"), b -> onClose()).bounds(cx + 4, y, 100, 20).build());
        ChEvents.refreshSoon();
    }

    private Item at(double mx, double my) {
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).contains(mx, my)) return items.get(i);
        }
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        dragging = at(event.x(), event.y());
        if (dragging == null) return false;
        grabX = event.x() - dragging.box[0];
        grabY = event.y() - dragging.box[1];
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        int x = (int) Math.round(event.x() - grabX), y = (int) Math.round(event.y() - grabY);
        dragging.move(Math.max(0, Math.min(x, this.width - dragging.box[2])), Math.max(0, Math.min(y, this.height - dragging.box[3])),
                this.width, this.height);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging == null) return super.mouseReleased(event);
        dragging = null;
        MacroSettings.save(s());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Item i = at(mouseX, mouseY);
        if (i == null || scrollY == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        i.scale(scrollY > 0 ? 1 : -1);
        MacroSettings.save(s());
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // Light tint instead of blur, so things can be placed against the real game view.
        g.fill(0, 0, this.width, this.height, 0x50000000);
        g.verticalLine(this.width / 2, 0, this.height, 0x20FFFFFF);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        Item hovered = dragging != null ? dragging : at(mouseX, mouseY);
        for (Item i : items) {
            i.box = i.draw(this, g);
            if (i.box[2] <= 0) continue;
            int x = i.box[0] - 2, y = i.box[1] - 2, w = i.box[2] + 4, h = i.box[3] + 4;
            g.outline(x, y, w, h, i == hovered ? Draw.ACCENT : i.on() ? 0x80FFFFFF : 0x40FFFFFF);
            if (i == hovered) {
                Component label = i.on() ? i.name : Component.translatable("macro_mod.hud.off", i.name);
                int ly = y > 12 ? y - 11 : y + h + 3;
                int lx = Math.max(2, Math.min(x, this.width - this.font.width(label) - 2));
                g.text(this.font, label, lx, ly, i.on() ? Draw.ACCENT : Draw.DIM, true);
            }
        }
        Component hint = Component.translatable("macro_mod.hud.hint");
        int hw = this.font.width(hint) + 16;
        Draw.round(g, (this.width - hw) / 2f, this.height - 50, hw, 16, 8, 0xD0101418);
        Draw.centered(g, this.font, hint, this.width / 2, this.height - 46, Draw.TEXT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Compat.setScreen(this.minecraft, parent);
    }
}
