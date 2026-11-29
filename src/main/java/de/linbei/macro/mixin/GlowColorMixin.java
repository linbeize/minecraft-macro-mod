package de.linbei.macro.mixin;

import de.linbei.macro.online.MineshaftCorpses;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Outline colour per corpse type (the outline normally uses the scoreboard team colour). */
@Mixin(Entity.class)
public abstract class GlowColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void macroMod$corpseGlowColor(CallbackInfoReturnable<Integer> cir) {
        int c = MineshaftCorpses.glowColor((Entity) (Object) this);
        if (c >= 0) cir.setReturnValue(c);
    }
}
