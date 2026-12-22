package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.GhostPickaxe;
import de.linbei.macro.feature.SkyblockItems;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-side only: in singleplayer the same class also runs on the server thread. */
@Mixin(Player.class)
public abstract class PlayerPatchesMixin {
    /** Shortbows shoot on click; without an arrow the client does not start the pull animation. */
    @Inject(method = "getProjectile", at = @At("HEAD"), cancellable = true, require = 0)
    private void macroMod$noShortbowPull(ItemStack weapon, CallbackInfoReturnable<ItemStack> cir) {
        if (((Player) (Object) this).level().isClientSide() && weapon.is(Items.BOW) && Feature.NO_SHORTBOW_PULL.on()
                && SkyblockItems.loreContains(weapon, "Shortbow: Instantly shoots!")) {
            cir.setReturnValue(ItemStack.EMPTY);
        }
    }

    @WrapOperation(method = "getDestroySpeed", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean macroMod$dungeonbreakerSpeed(Player self, Holder<MobEffect> effect, Operation<Boolean> original) {
        if (effect == MobEffects.MINING_FATIGUE && self.level().isClientSide() && GhostPickaxe.ignoreMiningFatigue()) return false;
        return original.call(self, effect);
    }
}
