package de.linbei.macro.mixin;

import de.linbei.macro.online.MineshaftCorpses;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes highlighted Mineshaft corpses render with the vanilla glowing outline. */
@Mixin(Minecraft.class)
public abstract class GlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void macroMod$corpseGlow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (MineshaftCorpses.glowColor(entity) >= 0) cir.setReturnValue(true);
    }
}
