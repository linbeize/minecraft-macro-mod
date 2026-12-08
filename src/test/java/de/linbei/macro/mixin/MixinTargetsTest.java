package de.linbei.macro.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.world.entity.Entity;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Mixin targets are only checked when the game starts; this catches a renamed method at build
 * time for every Minecraft version CI builds.
 */
class MixinTargetsTest {
    @Test
    void turnTargetExists() throws Exception {
        assertNotNull(Entity.class.getMethod("turn", double.class, double.class));
    }

    @Test
    void pongTargetExists() throws Exception {
        assertNotNull(ClientPacketListener.class.getMethod("handlePongResponse", ClientboundPongResponsePacket.class));
    }

    @Test
    void chatTargetsExist() throws Exception {
        assertNotNull(ChatComponent.class.getDeclaredMethod("addMessageToQueue", GuiMessage.class));
        assertNotNull(ChatComponent.class.getDeclaredMethod("addMessageToDisplayQueue", GuiMessage.class));
        assertEquals(List.class, ChatComponent.class.getDeclaredField("trimmedMessages").getType());
        assertEquals(boolean.class, ChatScreen.class.getMethod("mouseClicked", MouseButtonEvent.class, boolean.class).getReturnType());
    }
}
