package de.linbei.macro.mixin;

import de.linbei.macro.feature.ExperimentHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws marks over slots and sees which slots the player clicks. Clicks are never changed. */
@Mixin(AbstractContainerScreen.class)
public abstract class ContainerSlotMixin {
    @Inject(method = "extractSlot", at = @At("RETURN"), require = 0)
    private void macroMod$markSlot(GuiGraphicsExtractor g, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
        ExperimentHelper.drawSlot(this, g, slot);
    }

    @Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V",
            at = @At("HEAD"), require = 0)
    private void macroMod$onClick(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        ExperimentHelper.onClick(this, slot);
    }
}
