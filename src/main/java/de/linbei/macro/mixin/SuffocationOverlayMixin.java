package de.linbei.macro.mixin;

import de.linbei.macro.feature.Feature;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No block texture over the whole screen when the head is inside a block. */
@Mixin(ScreenEffectRenderer.class)
public abstract class SuffocationOverlayMixin {
    // Only used for this overlay. Its parameters differ between versions, so none are captured.
    @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true, require = 0)
    private static void macroMod$hideBlockOverlay(CallbackInfo ci) {
        if (Feature.NO_SUFFOCATION.on()) ci.cancel();
    }
}
