package de.linbei.macro.mixin;

import com.mojang.blaze3d.platform.InputConstants;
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
        // Not 1: on 26.3 (SDL3) 1 is the LEFT button and right is 3; use the per-version constant.
        if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || !MacroModClient.settings().chatCopy) return;
        if (ChatTools.copyAt(Minecraft.getInstance(), event.x(), event.y())) cir.setReturnValue(true);
    }
}
