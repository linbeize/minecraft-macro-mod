package de.linbei.macro.mixin;

import de.linbei.macro.ChatTools;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Longer chat history: vanilla drops messages beyond 100 (MAX_CHAT_HISTORY) in these two
 * methods. The 100s in the constructor / addRecentChat are your own sent-message history and are
 * left alone. require = 0: if a future version changes this, chat just stays vanilla.
 */
@Mixin(ChatComponent.class)
public abstract class ChatHistoryMixin {
    @ModifyConstant(method = {"addMessageToQueue", "addMessageToDisplayQueue"}, constant = @Constant(intValue = 100), require = 0)
    private int macroMod$longerHistory(int vanilla) {
        return ChatTools.historyLimit();
    }
}
