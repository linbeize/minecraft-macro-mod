package de.linbei.macro.mixin;

import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.TooltipScroll;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the tooltip scroller about the wheel; the screen still gets the event. */
@Mixin(MouseHandler.class)
public abstract class MouseWheelMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), require = 0)
    private void macroMod$onWheel(long window, double dx, double dy, CallbackInfo ci) {
        TooltipScroll.onWheel(Compat.screen(Minecraft.getInstance()), dx, dy);
    }
}
