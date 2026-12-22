package de.linbei.macro.mixin;

import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.Features;
import de.linbei.macro.feature.ServerTps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Watches time and sound packets, and optionally skips the "run this command?" screen. */
@Mixin(ClientPacketListener.class)
public abstract class GamePacketsMixin {
    @Inject(method = "handleSetTime", at = @At("HEAD"), require = 0)
    private void macroMod$onTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        // The handler runs twice: on the network thread when the packet arrives, then again on the
        // main thread. The first one has the exact time.
        if (!Minecraft.getInstance().isSameThread()) ServerTps.onTimePacket();
    }

    @Inject(method = "handleSoundEvent", at = @At("TAIL"), require = 0)
    private void macroMod$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        Features.onSound(packet);
    }

    @Inject(method = "openCommandSendConfirmationWindow", at = @At("HEAD"), cancellable = true, require = 0)
    private void macroMod$runCommandNow(String command, String messageKey, Screen screenAfterCommand, CallbackInfo ci) {
        if (!Feature.NO_COMMAND_CONFIRM.on()) return;
        Minecraft mc = Minecraft.getInstance();
        ((ClientPacketListener) (Object) this).send(new ServerboundChatCommandPacket(command));
        Compat.setScreen(mc, screenAfterCommand);
        ci.cancel();
    }
}
