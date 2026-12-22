package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import de.linbei.macro.feature.TooltipScroll;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Moves the tooltip by what was scrolled. */
@Mixin(GuiGraphicsExtractor.class)
public abstract class TooltipPositionMixin {
    @ModifyExpressionValue(method = "tooltip", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"))
    private Vector2ic macroMod$scrollTooltip(Vector2ic pos, @Local(argsOnly = true) Font font,
                                             @Local(argsOnly = true) List<ClientTooltipComponent> lines) {
        return TooltipScroll.place(pos, font, lines);
    }
}
