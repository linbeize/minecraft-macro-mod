package de.linbei.macro.mixin;

import de.linbei.macro.feature.Features;
import de.linbei.macro.feature.ServerTps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts server ticks: Hypixel sends one ping packet per tick. Vanilla still answers it. */
@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class ServerTickMixin {
    /** Runs on the network thread first, which has the exact time, then again on the main thread. */
    @Inject(method = "handlePing", at = @At("HEAD"), require = 0)
    private void macroMod$onPingArrived(ClientboundPingPacket packet, CallbackInfo ci) {
        if (!Minecraft.getInstance().isSameThread()) ServerTps.onPingPacket();
    }

    @Inject(method = "handlePing", at = @At("TAIL"), require = 0)
    private void macroMod$onPing(ClientboundPingPacket packet, CallbackInfo ci) {
        Features.onPingPacket();
    }
}
