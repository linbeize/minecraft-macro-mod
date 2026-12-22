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
        // Two columns (chat, party commands | XSDChat, Mineshaft sharing, corpses) when there is room, else one.
        boolean twoCols = this.width >= 380;
        int colW = twoCols ? Math.min(W, (this.width - 30) / 2) : Math.min(W, this.width - 20);
        int leftX = twoCols ? this.width / 2 - colW - 5 : (this.width - colW) / 2;
        int rightX = twoCols ? this.width / 2 + 5 : leftX;
        // Shrink the rows a little rather than running into the Done button on small windows.
        int count = Online.Option.values().length;
        int left = Online.Option.IRC.ordinal();
        int rows = twoCols ? Math.max(left, count - left) : count;
        int step = Math.max(14, Math.min(22, (this.height - 44 - 46 - 4) / rows));
        int y = 44;
        int rightY = 44;
        for (Online.Option o : Online.Option.values()) {
            boolean right = o.ordinal() >= Online.Option.IRC.ordinal();
            if (twoCols && right && o == Online.Option.IRC) y = rightY;
            if (!twoCols && o == Online.Option.IRC) y += 8; // gap before the online group
            String key = "macro_mod.online." + o.name().toLowerCase();
            Button b = Button.builder(Component.empty(), btn -> {
                        Online.set(o, !Online.get(o));
                        refresh();
                    })
                    .bounds(right ? rightX : leftX, y, colW, step - 2)
                    .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                    .build();
            buttons.put(o, addRenderableWidget(b));
            y += o == Online.Option.IRC ? step + 4 : step;
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds((this.width - 100) / 2, this.height - 28, 100, 20).build());
        refresh();
    }

    private void refresh() {
        boolean irc = Online.get(Online.Option.IRC);
        buttons.forEach((o, b) -> {
            b.setMessage(Component.translatable("macro_mod.online." + o.name().toLowerCase(), MacroModClient.onOff(Online.get(o))));
            if (o.needsIrc) b.active = irc;
        });
        buttons.get(Online.Option.SHAFT_AUTO_INVITE).active = irc && Online.get(Online.Option.SHAFT_BROADCAST);
        buttons.get(Online.Option.PARTY_TRANSFER).active = Online.get(Online.Option.PARTY_CMDS);
        buttons.get(Online.Option.PARTY_DUNGEON).active = Online.get(Online.Option.PARTY_CMDS);
        buttons.get(Online.Option.PARTY_DM_INVITE).active = Online.get(Online.Option.PARTY_CMDS);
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
