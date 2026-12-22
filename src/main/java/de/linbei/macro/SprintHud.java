package de.linbei.macro;

import de.linbei.macro.compat.Compat;
import de.linbei.macro.gui.HudEditScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Sprint / sneak / swim status on the HUD, with an optional "paper doll" (a small model of your
 * character). Own implementation of the feature set of the Toggle Sprint Display mod
 * (https://modrinth.com/mod/toggle-sprint-display, LGPL-3.0, by Aeltumn); no code is copied.
 *
 * <p>Held vs. toggled comes from the vanilla "Toggle Sprint / Toggle Sneak" options. A state is
 * shown while its key is "down" (in toggle mode that means switched on). Behaviour was checked
 * against the original mod's bytecode: all text is grey italic, always (no white/grey states).
 */
public final class SprintHud {
    public enum Anchor {
        TOP_LEFT(false, false), TOP_RIGHT(true, false), BOTTOM_LEFT(false, true), BOTTOM_RIGHT(true, true);

        public final boolean right;
        public final boolean bottom;

        Anchor(boolean right, boolean bottom) {
            this.right = right;
            this.bottom = bottom;
        }

        public static Anchor parse(String s, Anchor fallback) {
            try {
                return valueOf(s.trim().toUpperCase(java.util.Locale.ROOT));
            } catch (RuntimeException e) {
                return fallback;
            }
        }
    }

    /** 0 = verbose ("Sprint Held"), 1 = short ("Sprinting"), 2 = icon (emoji). */
    public static final int STYLE_FULL = 0, STYLE_SHORT = 1, STYLE_ICON = 2;
    public static final int MIN_SCALE = 50, MAX_SCALE = 300;
    private static final int DOLL_W = 28, DOLL_H = 44, GAP = 3;

    private SprintHud() {}

    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "sprint_display"),
                (graphics, deltaTracker) -> {
                    Minecraft mc = Minecraft.getInstance();
                    // The position editor draws its own copy.
                    if (!MacroModClient.settings().sprintHud || mc.player == null || Compat.screen(mc) instanceof HudEditScreen) return;
                    draw(graphics, mc, false);
                });
    }

    /** Default spot: top-left, below the other HUD elements. */
    public static void resetPosition(MacroSettings.Settings s) {
        s.sprintAnchor = Anchor.TOP_LEFT;
        s.sprintX = 6;
        s.sprintY = 120;
    }

    // ================================================================== layout (pure, tested)

    /** Top-left corner of a box of the given size anchored to a corner with offsets, kept on screen. */
    static int[] topLeft(Anchor a, int offX, int offY, int boxW, int boxH, int screenW, int screenH) {
        int x = a.right ? screenW - offX - boxW : offX;
        int y = a.bottom ? screenH - offY - boxH : offY;
        return new int[]{Math.max(0, Math.min(x, screenW - boxW)), Math.max(0, Math.min(y, screenH - boxH))};
    }

    /** The anchor (nearest corner) and offsets that put a box's top-left at (x, y). */
    record Placement(Anchor anchor, int offX, int offY) {}

    static Placement placementFor(int x, int y, int boxW, int boxH, int screenW, int screenH) {
        boolean right = x + boxW / 2 > screenW / 2;
        boolean bottom = y + boxH / 2 > screenH / 2;
        Anchor a = right ? (bottom ? Anchor.BOTTOM_RIGHT : Anchor.TOP_RIGHT) : (bottom ? Anchor.BOTTOM_LEFT : Anchor.TOP_LEFT);
        return new Placement(a, right ? screenW - x - boxW : x, bottom ? screenH - y - boxH : y);
    }

    /** Saves a box dragged to (x, y) relative to the nearest corner. */
    public static void moveTo(MacroSettings.Settings s, int x, int y, int boxW, int boxH, int screenW, int screenH) {
        Placement p = placementFor(x, y, boxW, boxH, screenW, screenH);
        s.sprintAnchor = p.anchor();
        s.sprintX = p.offX();
        s.sprintY = p.offY();
    }

    // ================================================================== text

    /** One status to show. kind is "sprint", "shift" or "swim". */
    record Entry(String kind, boolean toggled) {}

    private static final Style TEXT_STYLE = Style.EMPTY.applyFormat(ChatFormatting.GRAY).withItalic(true);

    /**
     * Which statuses to show, following the Toggle Sprint Display mod:
     * <ul>
     *   <li>sprint is shown while the sprint key is down; in the short and icon styles also while
     *       in the swimming pose (shown as "swimming" then), in the verbose style never as swimming;</li>
     *   <li>sneak is shown while the sneak key is down;</li>
     *   <li>"toggled" vs "held" is the vanilla toggle option of that key.</li>
     * </ul>
     */
    static List<Entry> entries(int style, boolean showSprint, boolean showSneak, boolean showSwim,
                               boolean sprintKeyDown, boolean sneakKeyDown, boolean swimmingPose,
                               boolean toggleSprint, boolean toggleSneak) {
        boolean sprint = showSprint && sprintKeyDown;
        boolean sneak = showSneak && sneakKeyDown;
        boolean swim = showSwim && swimmingPose;
        List<Entry> out = new ArrayList<>();
        if (sprint || (style != STYLE_FULL && swim)) {
            out.add(new Entry(style != STYLE_FULL && swim ? "swim" : "sprint", toggleSprint));
        }
        if (sneak) out.add(new Entry("shift", toggleSneak));
        return out;
    }

    /** The status lines to show now; with {@code preview}, sample lines for the position editor. */
    static List<Component> lines(Minecraft mc, boolean preview) {
        MacroSettings.Settings s = MacroModClient.settings();
        LocalPlayer player = mc.player;
        if (player == null) return new ArrayList<>();
        Options o = mc.options;
        boolean toggleSprint = o.toggleSprint().get();
        boolean toggleSneak = o.toggleCrouch().get();

        List<Entry> entries = preview
                ? entries(s.sprintStyle, s.sprintShowSprint, s.sprintShowSneak, s.sprintShowSwim, true, true, false, toggleSprint, toggleSneak)
                : entries(s.sprintStyle, s.sprintShowSprint, s.sprintShowSneak, s.sprintShowSwim,
                        o.keySprint.isDown(), o.keyShift.isDown(), player.isSwimming(), toggleSprint, toggleSneak);
        List<Component> out = new ArrayList<>();
        for (Entry e : entries) out.add(component(s.sprintStyle, e));
        // The preview can't be in the swimming pose; add a sample so the setting is visible.
        if (preview && s.sprintShowSwim && s.sprintStyle != STYLE_FULL) {
            out.add(component(s.sprintStyle, new Entry("swim", toggleSprint)));
        }
        if (s.sprintStyle == STYLE_ICON && !out.isEmpty()) {
            // Icons share one line, each followed by a space.
            MutableComponent joined = Component.empty();
            for (Component c : out) joined.append(c).append(" ");
            out = new ArrayList<>(List.of(joined));
        }
        return out;
    }

    /** Every line is drawn grey and italic, like the original mod. */
    private static Component component(int style, Entry e) {
        MutableComponent c;
        if (style == STYLE_ICON) {
            c = Component.translatable("macro_mod.sprint." + e.kind() + ".icon");
        } else if (style == STYLE_SHORT) {
            c = Component.translatable("macro_mod.sprint." + e.kind() + ".short");
        } else {
            c = Component.translatable("macro_mod.sprint." + e.kind() + ".long").append(" ")
                    .append(Component.translatable(e.toggled() ? "macro_mod.sprint.toggled" : "macro_mod.sprint.held"));
        }
        return c.withStyle(TEXT_STYLE);
    }

    // ================================================================== drawing

    /**
     * Draws the HUD at the saved position and returns its box {x, y, w, h} in GUI pixels.
     * {@code preview} shows sample text (position editor).
     */
    public static int[] draw(GuiGraphicsExtractor g, Minecraft mc, boolean preview) {
        MacroSettings.Settings s = MacroModClient.settings();
        Font font = mc.font;
        List<Component> lines = lines(mc, preview);
        boolean doll = s.sprintDoll;
        if (lines.isEmpty() && !doll) return new int[]{0, 0, 0, 0};

        float scale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, s.sprintScale)) / 100f;
        int textW = 0;
        for (Component c : lines) textW = Math.max(textW, font.width(c));
        int lineH = font.lineHeight; // no extra spacing, like the original
        int textH = lines.size() * lineH;
        int gap = doll && !lines.isEmpty() ? GAP : 0;
        int boxW = Math.max(textW, doll ? DOLL_W : 0);
        int boxH = textH + gap + (doll ? DOLL_H : 0);

        int bw = Math.round(boxW * scale), bh = Math.round(boxH * scale);
        int[] pos = topLeft(s.sprintAnchor, s.sprintX, s.sprintY, bw, bh, g.guiWidth(), g.guiHeight());
        int x = pos[0], y = pos[1];

        int dollTop = s.sprintDollBelow ? textH + gap : 0;
        int textTop = s.sprintDollBelow || !doll ? 0 : DOLL_H + gap;

        if (doll) {
            int dx = x + Math.round((boxW - DOLL_W) / 2f * scale);
            int dy = y + Math.round(dollTop * scale);
            drawDoll(g, mc, dx, dy, dx + Math.round(DOLL_W * scale), dy + Math.round(DOLL_H * scale));
            g.nextStratum(); // text goes on top of the model
        }

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        int ty = textTop;
        for (Component c : lines) {
            int tx = s.sprintAnchor.right ? boxW - font.width(c) : 0;
            g.text(font, c, tx, ty, 0xFFFFFFFF, true);
            ty += lineH;
        }
        g.pose().popMatrix();

        return new int[]{x, y, bw, bh};
    }

    /** A small front view of the player, like the inventory screen's, with the real pose. */
    private static void drawDoll(GuiGraphicsExtractor g, Minecraft mc, int x0, int y0, int x1, int y1) {
        LocalPlayer player = mc.player;
        if (player == null) return;
        EntityRenderState state = mc.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1.0f);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null; // no room for "show own name" here
        float height = 1.8f;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0f; // facing the viewer
            living.yRot = 180.0f;
            living.xRot = 0.0f;
            height = living.boundingBoxHeight;
        }
        float pixelsPerBlock = (y1 - y0) / 2.1f;
        Vector3f translation = new Vector3f(0.0f, height / 2.0f + 0.0625f, 0.0f);
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf camera = new Quaternionf().rotateX(0.0f);
        rotation.mul(camera);
        g.entity(state, pixelsPerBlock, translation, rotation, camera, x0, y0, x1, y1);
    }
}
