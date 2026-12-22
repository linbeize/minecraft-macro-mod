package de.linbei.macro.mixin;

import de.linbei.macro.feature.Features;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts server ticks: Hypixel sends one ping packet per tick. Vanilla still answers it. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ServerTickMixin {
    @Inject(method = "handlePing", at = @At("TAIL"), require = 0)
    private void macroMod$onPing(ClientboundPingPacket packet, CallbackInfo ci) {
        Features.onPingPacket();
    }
}
