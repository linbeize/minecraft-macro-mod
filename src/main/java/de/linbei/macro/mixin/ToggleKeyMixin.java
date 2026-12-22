package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.linbei.macro.feature.ToggleUse;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.ToggleKeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets the use key toggle while certain items are held, without touching the vanilla option. */
@Mixin(ToggleKeyMapping.class)
public abstract class ToggleKeyMixin {
    @ModifyExpressionValue(method = {"setDown", "release", "shouldSetOnIngameFocus"},
            at = @At(value = "INVOKE", target = "Ljava/util/function/BooleanSupplier;getAsBoolean()Z"), require = 0)
    private boolean macroMod$forceToggle(boolean toggles) {
        return toggles || ToggleUse.forces((KeyMapping) (Object) this);
    }
}
