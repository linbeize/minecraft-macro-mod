package de.linbei.macro.mixin;

import com.google.common.hash.HashCode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.fog.environment.LavaFogEnvironment;
import net.minecraft.client.renderer.fog.environment.PowderedSnowFogEnvironment;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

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
    void ownNameTargetExists() throws Exception {
        assertEquals(boolean.class, LivingEntityRenderer.class.getDeclaredMethod("shouldShowName", LivingEntity.class, double.class).getReturnType());
        assertEquals(Entity.class, Minecraft.class.getMethod("getCameraEntity").getReturnType());
    }

    @Test
    void hideArmorTargetExists() throws Exception {
        assertNotNull(AvatarRenderer.class.getMethod("extractRenderState", Avatar.class, AvatarRenderState.class, float.class));
        // the equipment must be filled in by this method, before the mixin clears it at the end
        assertCalls(AvatarRenderer.class, "extractRenderState", "net/minecraft/client/renderer/entity/HumanoidMobRenderer", "extractHumanoidRenderState");
    }

    @Test
    void packCacheTargetsExist() throws Exception {
        assertNotNull(ServerPackManager.class.getMethod("pushPack", UUID.class, URL.class, HashCode.class));
        assertNotNull(ServerPackManager.class.getMethod("popAll"));
        assertNotNull(ServerPackManager.class.getMethod("popPack", UUID.class));
        assertNotNull(DownloadedPackSource.class.getMethod("popPack", UUID.class));
        assertNotNull(DownloadedPackSource.class.getMethod("popAll"));
        assertNotNull(DownloadedPackSource.class.getMethod("cleanupAfterDisconnect"));
    }

    @Test
    void chatTargetsExist() throws Exception {
        assertNotNull(ChatComponent.class.getDeclaredMethod("addMessageToQueue", GuiMessage.class));
        assertNotNull(ChatComponent.class.getDeclaredMethod("addMessageToDisplayQueue", GuiMessage.class));
        assertEquals(List.class, ChatComponent.class.getDeclaredField("trimmedMessages").getType());
        assertEquals(boolean.class, ChatScreen.class.getMethod("mouseClicked", MouseButtonEvent.class, boolean.class).getReturnType());
    }

    /** The optional mixins ({@code require = 0}) would otherwise stop working silently. */
    @Test
    void featureTargetsExist() throws Exception {
        assertNotNull(ClientCommonPacketListenerImpl.class.getMethod("handlePing", ClientboundPingPacket.class));
        assertNotNull(ClientPacketListener.class.getMethod("handleSetTime", ClientboundSetTimePacket.class));
        assertNotNull(ClientPacketListener.class.getMethod("handleSoundEvent", ClientboundSoundPacket.class));
        assertNotNull(ClientPacketListener.class.getDeclaredMethod("openCommandSendConfirmationWindow", String.class, String.class, Screen.class));
        assertNotNull(ClientPacketListener.class.getMethod("handleParticleEvent", ClientboundLevelParticlesPacket.class));
        assertNotNull(ClientPacketListener.class.getMethod("handleAddEntity", ClientboundAddEntityPacket.class));
        assertNotNull(MouseHandler.class.getDeclaredMethod("onScroll", long.class, double.class, double.class));
        assertEquals(1, Arrays.stream(ScreenEffectRenderer.class.getDeclaredMethods()).filter(m -> m.getName().equals("submitBlockSprite")).count());
        assertEquals(1, Arrays.stream(GuiGraphicsExtractor.class.getDeclaredMethods()).filter(m -> m.getName().equals("tooltip")).count());
    }

    @Test
    void featureCallsExist() throws Exception {
        assertCalls(LavaFogEnvironment.class, "setupFog", "net/minecraft/world/entity/Entity", "isSpectator");
        assertCalls(PowderedSnowFogEnvironment.class, "setupFog", "net/minecraft/world/entity/Entity", "isSpectator");
        assertCalls(GuiGraphicsExtractor.class, "tooltip",
                "net/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner", "positionTooltip");
        assertCalls(ServerNameResolver.class, "resolveAddress", "net/minecraft/client/multiplayer/resolver/ServerAddressResolver", "resolve");
    }

    private static void assertCalls(Class<?> owner, String method, String callOwner, String callName) throws Exception {
        ClassNode node = new ClassNode();
        try (InputStream in = owner.getResourceAsStream("/" + owner.getName().replace('.', '/') + ".class")) {
            new ClassReader(in).accept(node, 0);
        }
        boolean found = node.methods.stream().filter(m -> m.name.equals(method))
                .flatMap(m -> Arrays.stream(m.instructions.toArray()))
                .anyMatch(i -> i instanceof MethodInsnNode c && c.owner.equals(callOwner) && c.name.equals(callName));
        assertTrue(found, owner.getSimpleName() + "." + method + " calls " + callName);
    }
}
