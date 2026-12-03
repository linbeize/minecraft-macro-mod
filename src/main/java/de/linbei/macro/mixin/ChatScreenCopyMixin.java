package de.linbei.macro.mixin;

import de.linbei.macro.ChatTools;
import de.linbei.macro.MacroModClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Right-click a chat line (with chat open) to copy that message. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenCopyMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void macroMod$copyOnRightClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (event.button() != 1 || !MacroModClient.settings().chatCopy) return;
        if (ChatTools.copyAt(Minecraft.getInstance(), event.x(), event.y())) cir.setReturnValue(true);
    }
}
