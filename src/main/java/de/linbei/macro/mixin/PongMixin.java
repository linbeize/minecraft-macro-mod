package de.linbei.macro.mixin;

import de.linbei.macro.online.PingMeter;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sees every pong the server sends back, to time our own ping requests. Does not change anything. */
@Mixin(ClientPacketListener.class)
public abstract class PongMixin {
    @Inject(method = "handlePongResponse", at = @At("HEAD"), require = 0)
    private void macroMod$onPong(ClientboundPongResponsePacket packet, CallbackInfo ci) {
        PingMeter.onPong(packet.time());
    }
}
