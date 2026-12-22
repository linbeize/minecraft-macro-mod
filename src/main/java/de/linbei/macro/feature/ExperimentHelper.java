package de.linbei.macro.feature;

import de.linbei.macro.gui.Draw;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Marks the next slot of the Experimentation Table games. The player does all the clicking. */
public final class ExperimentHelper {
    private static Experiments game;
    private static ContainerScreen screen;

    private ExperimentHelper() {}

    static void init() {
        ScreenEvents.BEFORE_INIT.register((mc, s, w, h) -> {
            if (s == screen) return; // only resized
            game = null;
            screen = null;
            if (!(s instanceof ContainerScreen c)) return;
            game = Experiments.forTitle(c.getTitle().getString());
            if (game != null) screen = c;
        });
        ScreenEvents.AFTER_INIT.register((mc, s, w, h) -> {
            if (s == screen && game != null) ScreenEvents.afterTick(s).register(ExperimentHelper::tick);
        });
    }

    private static void tick(Screen s) {
        if (s != screen || game == null) return;
        Container menu = screen.getMenu().getContainer();
        if (menu.getContainerSize() > Experiments.STATUS_SLOT) game.tick(i -> cell(menu.getItem(i)));
    }

    private static Experiments.Cell cell(ItemStack stack) {
        return new Experiments.Cell(stack.getHoverName().getString().trim(),
                color(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath()), stack.hasFoil());
    }

    /** Notes change between glass and terracotta of the same colour when they light up. */
    static String color(String item) {
        return item.replaceFirst("_(stained_glass|stained_glass_pane|terracotta|glazed_terracotta|wool|concrete|dye)$", "");
    }

    private static boolean shows(Object s, Slot slot) {
        return s == screen && game != null && slot != null && Feature.EXPERIMENTS.on()
                && slot.container == screen.getMenu().getContainer();
    }

    /** Called with the clicks the player makes, to know which one is next. */
    public static void onClick(Object s, Slot slot) {
        if (shows(s, slot)) game.clicked(slot.getContainerSlot());
    }

    public static void drawSlot(Object s, GuiGraphicsExtractor g, Slot slot) {
        if (!shows(s, slot)) return;
        int turn = game.turn(slot.getContainerSlot());
        if (turn < 0) return;
        int color = turn == 0 ? Draw.GOOD : turn == 1 ? Draw.WARN : 0xFF8C99A8;
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, Draw.alpha(color, turn == 0 ? 0.75f : turn == 1 ? 0.5f : 0.3f));
        Font font = Minecraft.getInstance().font;
        String n = String.valueOf(game.step() + turn);
        g.text(font, n, slot.x + 8 - font.width(n) / 2, slot.y + 4, 0xFFFFFFFF, true);
    }
}
