package de.linbei.macro;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.compat.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Settings for the sprint / sneak / swim display; drag the box to move it (it snaps to the nearest corner). */
public class SprintHudScreen extends Screen {
    private static final int STEP = 10;

    private final Screen parent;
    private Button toggleBtn, styleBtn, sprintBtn, sneakBtn, swimBtn, dollBtn, dollPosBtn, scaleBtn;
    private int[] box = {0, 0, 0, 0};
    private boolean dragging;
    private double grabX;
    private double grabY;

    public SprintHudScreen(Screen parent) {
        super(Component.translatable("macro_mod.sprint.screen"));
        this.parent = parent;
    }

    private static MacroSettings.Settings s() {
        return MacroModClient.settings();
    }

    @Override
    protected void init() {
        int bw = Math.min(100, (this.width - 20 - 12) / 4);
        int rowW = bw * 4 + 12;
        int x0 = (this.width - rowW) / 2;
        int y1 = this.height - 76, y2 = this.height - 52, y3 = this.height - 28;

        toggleBtn = add(0, x0, y1, bw, "macro_mod.sprint.toggle.tooltip", b -> { s().sprintHud = !s().sprintHud; changed(); });
        styleBtn = add(1, x0, y1, bw, "macro_mod.sprint.style.tooltip", b -> { s().sprintStyle = (s().sprintStyle + 1) % 3; changed(); });
        sprintBtn = add(2, x0, y1, bw, "macro_mod.sprint.show_sprint.tooltip", b -> { s().sprintShowSprint = !s().sprintShowSprint; changed(); });
        sneakBtn = add(3, x0, y1, bw, "macro_mod.sprint.show_sneak.tooltip", b -> { s().sprintShowSneak = !s().sprintShowSneak; changed(); });

        swimBtn = add(0, x0, y2, bw, "macro_mod.sprint.show_swim.tooltip", b -> { s().sprintShowSwim = !s().sprintShowSwim; changed(); });
        dollBtn = add(1, x0, y2, bw, "macro_mod.sprint.doll.tooltip", b -> { s().sprintDoll = !s().sprintDoll; changed(); });
        dollPosBtn = add(2, x0, y2, bw, "macro_mod.sprint.doll_pos.tooltip", b -> { s().sprintDollBelow = !s().sprintDollBelow; changed(); });
        add(3, x0, y2, bw, null, b -> { SprintHud.resetPosition(s()); changed(); }).setMessage(Component.translatable("macro_mod.sprint.reset"));

        add(0, x0, y3, bw, null, b -> { s().sprintScale = Math.max(SprintHud.MIN_SCALE, s().sprintScale - STEP); changed(); }).setMessage(Component.literal("-"));
        scaleBtn = add(1, x0, y3, bw, "macro_mod.sprint.scale.tooltip", b -> { s().sprintScale = 100; changed(); });
        add(2, x0, y3, bw, null, b -> { s().sprintScale = Math.min(SprintHud.MAX_SCALE, s().sprintScale + STEP); changed(); }).setMessage(Component.literal("+"));
        add(3, x0, y3, bw, null, b -> onClose()).setMessage(Component.translatable("gui.done"));
        refreshLabels();
    }

    private Button add(int col, int x0, int y, int bw, String tooltipKey, Button.OnPress press) {
        Button.Builder b = Button.builder(Component.empty(), press).bounds(x0 + col * (bw + 4), y, bw, 20);
        if (tooltipKey != null) b.tooltip(Tooltip.create(Component.translatable(tooltipKey)));
        return addRenderableWidget(b.build());
    }

    private void changed() {
        MacroSettings.save(s());
        refreshLabels();
    }

    private void refreshLabels() {
        MacroSettings.Settings s = s();
        toggleBtn.setMessage(Component.translatable("macro_mod.sprint.toggle", MacroModClient.onOff(s.sprintHud)));
        styleBtn.setMessage(Component.translatable("macro_mod.sprint.style",
                Component.translatable("macro_mod.sprint.style." + new String[]{"full", "short", "icon"}[Math.floorMod(s.sprintStyle, 3)])));
        sprintBtn.setMessage(Component.translatable("macro_mod.sprint.show_sprint", MacroModClient.onOff(s.sprintShowSprint)));
        sneakBtn.setMessage(Component.translatable("macro_mod.sprint.show_sneak", MacroModClient.onOff(s.sprintShowSneak)));
        swimBtn.setMessage(Component.translatable("macro_mod.sprint.show_swim", MacroModClient.onOff(s.sprintShowSwim)));
        dollBtn.setMessage(Component.translatable("macro_mod.sprint.doll", MacroModClient.onOff(s.sprintDoll)));
        dollPosBtn.setMessage(Component.translatable("macro_mod.sprint.doll_pos",
                Component.translatable(s.sprintDollBelow ? "macro_mod.sprint.below" : "macro_mod.sprint.above")));
        dollPosBtn.active = s.sprintDoll;
        scaleBtn.setMessage(Component.translatable("macro_mod.sprint.scale", s.sprintScale));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y();
        // Per-version constant: left is 0 on 26.2 but 1 on 26.3 (SDL3).
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && mx >= box[0] && mx < box[0] + box[2] && my >= box[1] && my < box[1] + box[3]) {
            dragging = true;
            grabX = mx - box[0];
            grabY = my - box[1];
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) {
            // The box includes a 2 px margin around the content; the saved position is the content.
            int x = (int) Math.round(event.x() - grabX) + 2;
            int y = (int) Math.round(event.y() - grabY) + 2;
            int w = Math.max(1, box[2] - 4), h = Math.max(1, box[3] - 4);
            SprintHud.Placement p = SprintHud.placementFor(
                    Math.max(0, Math.min(x, this.width - w)), Math.max(0, Math.min(y, this.height - h)), w, h, this.width, this.height);
            s().sprintAnchor = p.anchor();
            s().sprintX = p.offX();
            s().sprintY = p.offY();
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) {
            dragging = false;
            MacroSettings.save(s());
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Wheel over the box changes the size.
        if (mouseX >= box[0] && mouseX < box[0] + box[2] && mouseY >= box[1] && mouseY < box[1] + box[3] && scrollY != 0) {
            int next = s().sprintScale + (scrollY > 0 ? STEP : -STEP);
            s().sprintScale = Math.max(SprintHud.MIN_SCALE, Math.min(SprintHud.MAX_SCALE, next));
            changed();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // Light tint instead of blur, so the display can be placed against the real game view.
        g.fill(0, 0, this.width, this.height, 0x40000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        box = SprintHud.draw(g, this.minecraft, true, true);
        Component hint = Component.translatable(s().sprintHud ? "macro_mod.sprint.drag_hint" : "macro_mod.sprint.off_hint");
        g.text(this.font, hint, (this.width - this.font.width(hint)) / 2, this.height - 92, 0xFFE0E0E0, true);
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
