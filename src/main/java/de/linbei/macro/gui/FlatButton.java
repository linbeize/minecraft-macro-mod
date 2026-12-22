package de.linbei.macro.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

/** A vanilla button in the look of {@link LinbeiScreen}. */
public final class FlatButton extends Button {
    private FlatButton(int x, int y, int w, int h, Component message, OnPress press) {
        super(x, y, w, h, message, press, DEFAULT_NARRATION);
    }

    public static Flat flat(Component message, OnPress press) {
        return new Flat(message, press);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Font font = Minecraft.getInstance().font;
        boolean hot = this.active && isHoveredOrFocused();
        Draw.round(g, getX(), getY(), getWidth(), getHeight(), 6, !this.active ? 0x6039424D : hot ? 0xFF4A5766 : 0xFF39424D);
        String full = getMessage().getString();
        int y = getY() + (getHeight() - 8) / 2;
        if (font.width(getMessage()) <= getWidth() - 6) {
            Draw.centered(g, font, getMessage(), getX() + getWidth() / 2, y, this.active ? Draw.TEXT : Draw.FAINT);
        } else {
            g.text(font, Draw.fit(font, Component.literal(full), getWidth() - 6), getX() + 3, y, this.active ? Draw.TEXT : Draw.FAINT, false);
        }
    }

    public static final class Flat {
        private final Component message;
        private final OnPress press;
        private Tooltip tooltip;
        private int x, y, w = 100, h = 20;

        private Flat(Component message, OnPress press) {
            this.message = message;
            this.press = press;
        }

        public Flat size(int w, int h) {
            this.w = w;
            this.h = h;
            return this;
        }

        public Flat bounds(int x, int y, int w, int h) {
            this.x = x;
            this.y = y;
            return size(w, h);
        }

        public Flat tooltip(Tooltip tooltip) {
            this.tooltip = tooltip;
            return this;
        }

        public FlatButton build() {
            FlatButton b = new FlatButton(x, y, w, h, message, press);
            b.setTooltip(tooltip);
            return b;
        }
    }
}
