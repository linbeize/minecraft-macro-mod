package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.compat.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.EnumMap;
import java.util.Map;

/** Switches for XSDChat and Mineshaft sharing. */
public class OnlineScreen extends Screen {
    private static final int W = 240;

    private final Screen parent;
    private final Map<Online.Option, Button> buttons = new EnumMap<>(Online.Option.class);

    public OnlineScreen(Screen parent) {
        super(Component.translatable("macro_mod.online.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = (this.width - W) / 2;
        int y = 44;
        for (Online.Option o : Online.Option.values()) {
            String key = "macro_mod.online." + o.name().toLowerCase();
            Button b = Button.builder(Component.empty(), btn -> {
                        Online.set(o, !Online.get(o));
                        refresh();
                    })
                    .bounds(x, y, W, 20)
                    .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                    .build();
            buttons.put(o, addRenderableWidget(b));
            y += o == Online.Option.JOIN_TIP || o == Online.Option.CORPSE ? 32 : 24;
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds((this.width - 100) / 2, this.height - 28, 100, 20).build());
        refresh();
    }

    private void refresh() {
        boolean irc = Online.get(Online.Option.IRC);
        buttons.forEach((o, b) -> {
            b.setMessage(Component.translatable("macro_mod.online." + o.name().toLowerCase(), MacroModClient.onOff(Online.get(o))));
            if (o != Online.Option.IRC && o != Online.Option.CORPSE) b.active = irc;
        });
        buttons.get(Online.Option.SHAFT_AUTO_INVITE).active = irc && Online.get(Online.Option.SHAFT_BROADCAST);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        g.text(this.font, this.title, (this.width - this.font.width(this.title)) / 2, 12, 0xFFFFFFFF, true);
        Component status = Component.translatable("macro_mod.xsdc.status", Online.statusText());
        g.text(this.font, status, (this.width - this.font.width(status)) / 2, 26, 0xFFE0E0E0, true);
        Component note = Component.translatable("macro_mod.online.note");
        g.text(this.font, note, (this.width - this.font.width(note)) / 2, this.height - 42, 0xFF909090, false);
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
