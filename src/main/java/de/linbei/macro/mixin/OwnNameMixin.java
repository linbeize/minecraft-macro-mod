package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.linbei.macro.MacroModClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Shows your own name tag in third person and in the inventory, like "Who am I?" by Foksha:
 * vanilla hides the name of the entity the camera belongs to, so tell it there is none.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class OwnNameMixin {
    @ModifyExpressionValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;getCameraEntity()Lnet/minecraft/world/entity/Entity;"))
    private Entity macroMod$showOwnName(Entity camera) {
        return MacroModClient.settings().showOwnName ? null : camera;
    }
}
