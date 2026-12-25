package de.linbei.macro.mixin;

import de.linbei.macro.feature.Feature;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws players without armor. Only the render state is changed, never the items themselves. */
@Mixin(AvatarRenderer.class)
public abstract class HideArmorMixin {
    @Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
    private void macroMod$hideArmor(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        if (!Feature.HIDE_ARMOR.on() || !(entity instanceof Player)) return;
        // Hypixel's NPCs and player-shaped mobs have version 2 UUIDs; their armor tells them apart.
        if (entity != Minecraft.getInstance().player
                && (!Feature.HIDE_ARMOR_OTHERS.on() || entity.getUUID().version() == 2)) return;

        if (!state.chestEquipment.has(DataComponents.GLIDER)) state.chestEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        if (Feature.HIDE_ARMOR_HEAD.on()) {
            state.headEquipment = ItemStack.EMPTY;
            // skulls and blocks are drawn separately from armor
            state.headItem.clear();
            state.wornHeadType = null;
            state.wornHeadProfile = null;
        }
    }
}
