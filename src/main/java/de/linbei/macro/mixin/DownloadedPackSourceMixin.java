package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.linbei.macro.PackCache;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.UUID;

/** Lets PackCache decide what happens to loaded server packs instead of dropping them all. */
@Mixin(DownloadedPackSource.class)
public abstract class DownloadedPackSourceMixin {
    private static final String POP_ALL = "Lnet/minecraft/client/resources/server/ServerPackManager;popAll()V";

    @WrapOperation(method = "cleanupAfterDisconnect", at = @At(value = "INVOKE", target = POP_ALL))
    private void macroMod$keepOnDisconnect(ServerPackManager manager, Operation<Void> original) {
        if (!PackCache.onDisconnect(manager)) original.call(manager);
    }

    @WrapOperation(method = "popPack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/resources/server/ServerPackManager;popPack(Ljava/util/UUID;)V"))
    private void macroMod$delayPop(ServerPackManager manager, UUID id, Operation<Void> original) {
        if (!PackCache.onPop(manager, id)) original.call(manager, id);
    }

    @WrapOperation(method = "popAll", at = @At(value = "INVOKE", target = POP_ALL))
    private void macroMod$delayPopAll(ServerPackManager manager, Operation<Void> original) {
        if (!PackCache.onPopAll(manager)) original.call(manager);
    }
}
