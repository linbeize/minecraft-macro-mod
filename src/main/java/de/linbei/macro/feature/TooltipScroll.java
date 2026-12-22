package de.linbei.macro.feature;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.gui.LinbeiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.input.KeyEvent;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.util.List;

/**
 * Moves tooltips with the mouse wheel, so ones taller than the screen can be read. Own
 * implementation of the behaviour of Tooltip Scroll (MIT, by Provismet).
 */
public final class TooltipScroll {
    private static final long GONE_MS = 100;
    private static final int TOP_MARGIN = 4;

    private static float x, y, targetX, targetY;
    private static long lastShown;
    private static long lastFrame;
    private static int lastContent;

    private TooltipScroll() {}

    /** Where to draw the tooltip that vanilla wants to put at {@code pos}. */
    public static Vector2ic place(Vector2ic pos, Font font, List<ClientTooltipComponent> lines) {
        if (!Feature.TOOLTIP_SCROLL.on() || lines.isEmpty()) return pos;
        long now = System.currentTimeMillis();
        // Line count and first line: a countdown further down must not reset the position.
        int content = lines.size() * 31 + lines.getFirst().getWidth(font);
        boolean gone = now - lastShown > GONE_MS;
        if (content != lastContent || gone && Feature.TOOLTIP_RESET.on()) reset();
        lastContent = content;
        lastShown = now;

        long nano = System.nanoTime();
        float frames = Math.min(6, (nano - lastFrame) / 1e9f * 60);
        lastFrame = nano;
        float ease = 1 - (float) Math.pow(1 - Num.TOOLTIP_SMOOTHNESS.get() / 100.0, frames);
        x += (targetX - x) * ease;
        y += (targetY - y) * ease;

        int top = pos.y();
        // Vanilla keeps the bottom on screen when a tooltip is too tall; start with the top instead.
        if (Feature.TOOLTIP_TOP.on()) top = Math.max(TOP_MARGIN, top);
        return new Vector2i(pos.x() + Math.round(x), top + Math.round(y));
    }

    public static void reset() {
        x = y = targetX = targetY = 0;
    }

    private static boolean usable(Screen screen) {
        // These use the wheel for their own lists.
        return screen != null && !(screen instanceof LinbeiScreen) && !(screen instanceof CreativeModeInventoryScreen)
                && Feature.TOOLTIP_SCROLL.on() && System.currentTimeMillis() - lastShown <= GONE_MS;
    }

    /** Mouse wheel moved. The screen still gets the event as well. */
    public static void onWheel(Screen screen, double dx, double dy) {
        if (!usable(screen)) return;
        float step = Num.TOOLTIP_WHEEL_STEP.get();
        if (Feature.TOOLTIP_SHIFT.on() && Minecraft.getInstance().hasShiftDown()) {
            move((float) (dx + dy) * step, 0);
        } else {
            move((float) dx * step, (float) dy * step);
        }
    }

    private static void move(float dx, float dy) {
        targetX += Feature.TOOLTIP_INVERT_X.on() ? -dx : dx;
        targetY += Feature.TOOLTIP_INVERT_Y.on() ? -dy : dy;
    }

    /** Key pressed (or repeating) in a screen. */
    static void onKey(Screen screen, KeyEvent e) {
        if (!usable(screen)) return;
        float step = Num.TOOLTIP_KEY_STEP.get();
        boolean wasd = Feature.TOOLTIP_WASD.on();
        int k = e.key();
        if (Keys.tooltipReset.matches(e)) reset();
        else if (Keys.tooltipUp.matches(e) || wasd && k == InputConstants.KEY_W) move(0, step);
        else if (Keys.tooltipDown.matches(e) || wasd && k == InputConstants.KEY_S) move(0, -step);
        else if (Keys.tooltipLeft.matches(e) || wasd && k == InputConstants.KEY_A) move(step, 0);
        else if (Keys.tooltipRight.matches(e) || wasd && k == InputConstants.KEY_D) move(-step, 0);
    }
}
