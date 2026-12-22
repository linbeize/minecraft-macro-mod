package de.linbei.macro.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.linbei.macro.feature.FastIpPing;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Servers entered as an IP address: skip the slow reverse DNS lookup of the blocklist check. */
@Mixin(ServerNameResolver.class)
public abstract class FastIpPingMixin {
    @ModifyExpressionValue(method = "resolveAddress", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/resolver/ServerAddressResolver;resolve(Lnet/minecraft/client/multiplayer/resolver/ServerAddress;)Ljava/util/Optional;"))
    private Optional<ResolvedServerAddress> macroMod$nameIpAddress(Optional<ResolvedServerAddress> resolved) {
        return resolved.map(FastIpPing::named);
    }
}
