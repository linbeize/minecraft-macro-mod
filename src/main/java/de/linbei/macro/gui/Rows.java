package de.linbei.macro.gui;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.Num;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** The kinds of lines on a settings page: a title and description on the left, a control on the right. */
final class Rows {
    private Rows() {}

    abstract static class Row {
        final Component title;
        /** May be null. */
        final Component desc;
        int indent;
        /** Greyed out (and not clickable) while this is false; {@code needs} says what is missing. */
        BooleanSupplier enabled = () -> true;
        Component needs;
        /** Extra search words, such as the English id. */
        String keywords = "";

        Row(Component title, Component desc) {
            this.title = title;
            this.desc = desc;
        }

        Row under(BooleanSupplier parentOn, Component parentName) {
            indent = 1;
            return needs(parentOn, parentName);
        }

        Row needs(BooleanSupplier on, Component name) {
            enabled = on;
            needs = name;
            return this;
        }

        int height() {
            return desc == null ? 20 : 30;
        }

        /** Width of the control, for the space left for the text. */
        abstract int controlWidth(Font font);

        /** Draws the control with its right edge at {@code right}, centred on {@code cy}. */
        abstract void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered);

        /** Left click; {@code fromRight} is the distance to the right edge of the control. */
        abstract void click(double fromRight);

        void drag(double fromRight) {}

        void release() {}
    }

    /** Group title inside a page. */
    static final class Header extends Row {
        Header(String key) {
            super(Component.translatable(key), null);
        }

        @Override int height() { return 20; }
        @Override int controlWidth(Font font) { return 0; }
        @Override void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {}
        @Override void click(double fromRight) {}
    }

    static final class Toggle extends Row {
        private static final int W = 24, H = 13;
        private final BooleanSupplier value;
        private final Consumer<Boolean> set;
        private float knob;
        private long lastFrame;

        Toggle(Component title, Component desc, BooleanSupplier value, Consumer<Boolean> set) {
            super(title, desc);
            this.value = value;
            this.set = set;
            this.knob = value.getAsBoolean() ? 1 : 0;
        }

        @Override int controlWidth(Font font) { return W; }

        @Override
        void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            knob += ((value.getAsBoolean() ? 1 : 0) - knob) * (1 - (float) Math.exp(-18 * dt));
            boolean usable = enabled.getAsBoolean();
            int track = Draw.mix(hovered ? 0xFF46515E : 0xFF39424D, Draw.ACCENT, knob);
            Draw.round(g, right - W, cy - H / 2f, W, H, H / 2f, usable ? track : Draw.alpha(track, 0.4f));
            Draw.round(g, right - W + 2 + knob * (W - H), cy - H / 2f + 2, H - 4, H - 4, H / 2f, usable ? 0xFFFFFFFF : 0x80FFFFFF);
        }

        @Override
        void click(double fromRight) {
            set.accept(!value.getAsBoolean());
        }
    }

    /** Text on a small button: runs an action or steps through choices. */
    static final class Action extends Row {
        private final Supplier<Component> label;
        private final Runnable run;

        Action(Component title, Component desc, Supplier<Component> label, Runnable run) {
            super(title, desc);
            this.label = label;
            this.run = run;
        }

        @Override int controlWidth(Font font) { return Math.max(40, font.width(label.get()) + 14); }

        @Override
        void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {
            button(g, font, label.get(), right, cy, controlWidth(font), hovered, enabled.getAsBoolean(), Draw.TEXT);
        }

        @Override
        void click(double fromRight) {
            run.run();
        }
    }

    private static void button(GuiGraphicsExtractor g, Font font, Component label, int right, int cy, int w, boolean hovered,
                               boolean usable, int color) {
        Draw.round(g, right - w, cy - 8, w, 16, 5, !usable ? 0x4039424D : hovered ? 0xFF4A5766 : 0xFF39424D);
        Draw.centered(g, font, label, right - w / 2, cy - 4, usable ? color : Draw.FAINT);
    }

    static final class Slider extends Row {
        private static final int W = 70, VALUE_W = 34;
        private final int min, max, step;
        private final IntSupplier value;
        private final IntConsumer live;
        private final Runnable save;
        private final String suffix;

        Slider(Component title, Component desc, int min, int max, int step, String suffix, IntSupplier value, IntConsumer live, Runnable save) {
            super(title, desc);
            this.min = min;
            this.max = max;
            this.step = step;
            this.suffix = suffix;
            this.value = value;
            this.live = live;
            this.save = save;
        }

        @Override int controlWidth(Font font) { return W + VALUE_W; }

        @Override
        void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {
            boolean usable = enabled.getAsBoolean();
            float t = Math.max(0, Math.min(1, (value.getAsInt() - min) / (float) (max - min)));
            int x = right - W;
            int color = usable ? Draw.ACCENT : 0xFF46515E;
            Draw.round(g, x, cy - 1.5f, W, 3, 1.5f, 0xFF39424D);
            if (t > 0.02f) Draw.round(g, x, cy - 1.5f, W * t, 3, 1.5f, color);
            Draw.round(g, x + (W - 9) * t, cy - 4.5f, 9, 9, 4.5f, usable ? 0xFFFFFFFF : 0xFF7A8592);
            String s = value.getAsInt() + suffix;
            g.text(font, s, x - 6 - font.width(s), cy - 4, usable ? Draw.TEXT : Draw.FAINT, false);
        }

        @Override
        void click(double fromRight) {
            drag(fromRight);
        }

        @Override
        void drag(double fromRight) {
            double t = Math.max(0, Math.min(1, 1 - (fromRight - 4.5) / (W - 9)));
            live.accept(Math.max(min, Math.min(max, min + (int) Math.round(t * (max - min) / step) * step)));
        }

        @Override
        void release() {
            save.run();
        }
    }

    static final class Key extends Row {
        private final KeyMapping key;
        boolean waiting;

        Key(Component title, Component desc, KeyMapping key) {
            super(title, desc);
            this.key = key;
        }

        private Component label() {
            return waiting ? Component.translatable("macro_mod.gui2.press_key") : key.getTranslatedKeyMessage();
        }

        @Override int controlWidth(Font font) { return Math.max(40, font.width(label()) + 14); }

        @Override
        void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {
            button(g, font, label(), right, cy, controlWidth(font), hovered, enabled.getAsBoolean(),
                    waiting ? Draw.WARN : conflict() != null ? Draw.DANGER : Draw.TEXT);
        }

        /** Another mapping on the same key, or null. */
        KeyMapping conflict() {
            if (key.isUnbound()) return null;
            for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
                if (other != key && other.same(key)) return other;
            }
            return null;
        }

        @Override
        void click(double fromRight) {
            waiting = true;
        }

        /** Esc cancels, Delete and Backspace remove the key. */
        void press(KeyEvent e) {
            waiting = false;
            if (e.isEscape()) return;
            boolean remove = e.key() == InputConstants.KEY_DELETE || e.key() == InputConstants.KEY_BACKSPACE;
            key.setKey(remove ? InputConstants.UNKNOWN : InputConstants.getKey(e));
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
        }
    }

    /** Shows the colour chosen with the sliders below it. */
    static final class Swatch extends Row {
        private static final int W = 70;
        private final IntSupplier color;

        Swatch(Component title, IntSupplier color) {
            super(title, null);
            this.color = color;
        }

        @Override int controlWidth(Font font) { return W + 50; }

        @Override
        void control(GuiGraphicsExtractor g, Font font, int right, int cy, boolean hovered) {
            boolean usable = enabled.getAsBoolean();
            int c = color.getAsInt();
            Draw.round(g, right - W, cy - 6, W, 12, 4, usable ? c : Draw.alpha(c, 0.4f));
            String hex = String.format("#%06X", c & 0xFFFFFF);
            g.text(font, hex, right - W - 6 - font.width(hex), cy - 4, usable ? Draw.TEXT : Draw.FAINT, false);
        }

        @Override void click(double fromRight) {}
    }

    // ------------------------------------------------------------------ shortcuts for the common cases

    static Toggle feature(Feature f) {
        Toggle t = new Toggle(Component.translatable(f.titleKey()), Component.translatable(f.descKey()), f::raw, f::set);
        t.keywords = f.id();
        if (f.parent != null) t.under(f.parent::on, Component.translatable(f.parent.titleKey()));
        return t;
    }

    static Slider number(Num n, String suffix) {
        Slider s = new Slider(Component.translatable(n.titleKey()), null, n.min, n.max, n.step, suffix, n::get, n::setLive, () -> n.set(n.get()));
        s.keywords = n.id();
        return s;
    }

    static Key key(KeyMapping k) {
        Key row = new Key(Component.translatable(k.getName()), null, k);
        row.keywords = "key 按键 快捷键 " + k.getName();
        return row;
    }
}
