package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.linbei.macro.feature.Feature;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** In lava and powder snow, see as far as spectators do. */
@Mixin({LavaFogEnvironment.class, PowderedSnowFogEnvironment.class})
public abstract class FluidFogMixin {
    @ModifyExpressionValue(method = "setupFog", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;isSpectator()Z"))
    private boolean macroMod$spectatorFog(boolean spectator) {
        return spectator || Feature.SPECTATOR_FOG.on();
    }
}
