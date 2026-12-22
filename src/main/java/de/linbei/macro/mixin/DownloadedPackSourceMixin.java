package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.linbei.macro.PackCache;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

/** Lets PackCache decide what happens to loaded server packs instead of dropping them all. */
@Mixin(DownloadedPackSource.class)
public abstract class DownloadedPackSourceMixin {
    private static final String POP_ALL = "Lnet/minecraft/client/resources/server/ServerPackManager;popAll()V";

    @WrapOperation(method = "cleanupAfterDisconnect", at = @At(value = "INVOKE", target = POP_ALL))
    private void macroMod$keepOnDisconnect(ServerPackManager manager, Operation<Void> original) {
        if (!PackCache.onDisconnect(manager)) original.call(manager);
    }

    @Inject(method = "popPack", at = @At("HEAD"))
    private void macroMod$logPop(UUID id, CallbackInfo ci) {
        PackCache.onPop(id);
    }

    @WrapOperation(method = "popAll", at = @At(value = "INVOKE", target = POP_ALL))
    private void macroMod$delayPopAll(ServerPackManager manager, Operation<Void> original) {
        if (!PackCache.onPopAll(manager)) original.call(manager);
    }
}
