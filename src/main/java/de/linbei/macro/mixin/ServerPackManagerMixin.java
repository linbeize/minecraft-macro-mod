package de.linbei.macro.mixin;

import com.google.common.hash.HashCode;
import de.linbei.macro.PackCache;
import net.minecraft.client.resources.server.ServerPackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.net.URL;
import java.util.UUID;

/** A pack that is still loaded from before is confirmed instead of being loaded again. */
@Mixin(ServerPackManager.class)
public abstract class ServerPackManagerMixin {
    @Inject(method = "pushPack", at = @At("HEAD"), cancellable = true)
    private void macroMod$claimLoadedPack(UUID id, URL url, HashCode hash, CallbackInfo ci) {
        if (PackCache.onPush((ServerPackManager) (Object) this, id, hash)) ci.cancel();
    }
}
