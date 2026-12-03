package de.linbei.macro;

import de.linbei.macro.compat.Compat;
import de.linbei.macro.mixin.ChatComponentAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.List;

/**
 * Chat extras: right-click a chat line to copy its message, and a much longer chat history
 * (vanilla keeps 100 messages). Both are client-only.
 */
public final class ChatTools {
    /** Practically unlimited, but bounded so memory can't grow forever in very long sessions. */
    public static final int LONG_HISTORY = 50_000;
    private static final int VANILLA_HISTORY = 100;

    private ChatTools() {}

    /** History cap used by the ChatComponent mixin. */
    public static int historyLimit() {
        return MacroModClient.settings().infiniteChat ? LONG_HISTORY : VANILLA_HISTORY;
    }

    /**
     * Copies the message under the mouse (whole message, not just the wrapped line) as plain text.
     * Returns false if there is no message there, so the click falls through to vanilla.
     */
    public static boolean copyAt(Minecraft mc, double mouseX, double mouseY) {
        ChatComponent chat = Compat.chat(mc);
        LineFinder finder = new LineFinder(mc.font, (float) mouseX, (float) mouseY);
        // Same call vanilla uses to find a clicked link, so positions always match the rendering.
        chat.captureClickableText(finder, mc.getWindow().getGuiScaledHeight(), Compat.guiTicks(mc),
                ChatComponent.DisplayMode.FOREGROUND);
        if (finder.hit == null) return false;

        GuiMessage message = findMessage(((ChatComponentAccessor) chat).macroMod$trimmedMessages(), finder.hit);
        String text = message != null ? message.content().getString() : plain(finder.hit);
        String stripped = ChatFormatting.stripFormatting(text);
        text = stripped == null ? text : stripped;
        if (text.isBlank()) return false;

        mc.keyboardHandler.setClipboard(text);
        if (mc.player != null) {
            mc.player.sendOverlayMessage(Component.translatable("macro_mod.chat.copied",
                    text.length() > 40 ? text.substring(0, 40) + "…" : text).withStyle(ChatFormatting.GREEN));
        }
        return true;
    }

    private static GuiMessage findMessage(List<GuiMessage.Line> lines, FormattedCharSequence seq) {
        for (GuiMessage.Line line : lines) {
            if (line.content() == seq) return line.parent();
        }
        // Fallback if the renderer ever wraps the sequence: compare the visible text.
        String wanted = plain(seq);
        for (GuiMessage.Line line : lines) {
            if (plain(line.content()).equals(wanted)) return line.parent();
        }
        return null;
    }

    private static String plain(FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((index, style, codePoint) -> {
            sb.appendCodePoint(codePoint);
            return true;
        });
        return sb.toString();
    }

    /** Receives each visible chat line with its position; remembers the one under the mouse. */
    private static final class LineFinder implements ActiveTextCollector {
        private final Font font;
        private final float mouseX;
        private final float mouseY;
        private Parameters defaults = new Parameters(new Matrix3x2f());
        FormattedCharSequence hit;

        LineFinder(Font font, float mouseX, float mouseY) {
            this.font = font;
            this.mouseX = mouseX;
            this.mouseY = mouseY;
        }

        @Override
        public Parameters defaultParameters() {
            return defaults;
        }

        @Override
        public void defaultParameters(Parameters parameters) {
            this.defaults = parameters;
        }

        @Override
        public void accept(TextAlignment alignment, int x, int y, Parameters params, FormattedCharSequence text) {
            // Mouse in the line's own coordinates (the chat is scaled/translated by the pose).
            Vector2f local = new Matrix3x2f(params.pose()).invert().transformPosition(new Vector2f(mouseX, mouseY));
            int left = alignment.calculateLeft(x, font, text);
            // Whole row counts (also the empty space right of short lines), not only the glyphs.
            if (local.y >= y - 1 && local.y < y + font.lineHeight && local.x >= left - 4 && local.x <= left + 330) {
                hit = text;
            }
        }

        @Override
        public void acceptScrolling(Component message, int centerX, int left, int right, int top, int bottom, Parameters params) {
        }
    }
}
