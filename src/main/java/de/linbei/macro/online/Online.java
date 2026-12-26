package de.linbei.macro.online;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.Features;
import de.linbei.macro.gui.LinbeiScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Online features ported from Skydiao: XSDChat (/xsdc) and Glacite Mineshaft sharing. */
public final class Online {
    private static ClientLevel lastLevel;

    private Online() {}

    public static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) return true;
            String text = XsdChat.clean(message.getString());
            if (HypixelLocation.onChat(text)) return false;
            if (settings().ircEnabled) MineshaftShare.onChat(text);
            boolean hide = PartyCommands.shouldHide(text); // the /p list reply we asked for
            if (Minecraft.getInstance().player != null) PartyCommands.onChat(text, Minecraft.getInstance().getUser().getName());
            return !hide;
        });
        // Channel mode: divert plain chat to XSDChat. Never let it fall through to the server
        // (public chat) when XSDChat is down; the player meant to talk in XSDChat.
        ClientSendMessageEvents.ALLOW_CHAT.register(message -> {
            if (!channel || !settings().ircEnabled) return true;
            sendChat(message);
            return false;
        });
        MineshaftCorpses.register();
        registerCommands();
        if (settings().ircEnabled) XsdChat.setEnabled(true);
    }

    public static void tick(Minecraft mc) {
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            MineshaftShare.onWorldChanged();
            MineshaftCorpses.onWorldChanged();
            HypixelLocation.onWorldChanged();
            PartyCommands.onWorldChanged();
        }
        MacroSettings.Settings s = settings();
        boolean shaft = s.ircEnabled && (s.shaftBroadcast || s.shaftReceive);
        HypixelLocation.tick(shaft || s.corpseHighlight || s.chEvents, Features.needArea());
        Tasks.tick();
        if (s.ircEnabled) MineshaftShare.tick();
        MineshaftCorpses.tick(mc);
        PartyCommands.tick(mc);
        PingMeter.tick(mc);
    }

    private static MacroSettings.Settings settings() {
        return MacroModClient.settings();
    }

    // ================================================================== settings

    public enum Option {
        CHAT_COPY(false), INFINITE_CHAT(false), UPDATE_CHECK(false), OWN_NAME(false),
        PARTY_CMDS(false), PARTY_TRANSFER(false), PARTY_DUNGEON(false), PARTY_DM_INVITE(false),
        IRC(false),
        JOIN_TIP(true), SHAFT_RECEIVE(true), SHAFT_BROADCAST(true), SHAFT_AUTO_INVITE(true), CORPSE(false),
        PACK_CACHE(false);

        /** Only usable while live chat (XSDChat) is on. */
        public final boolean needsIrc;

        Option(boolean needsIrc) {
            this.needsIrc = needsIrc;
        }
    }

    public static boolean get(Option o) {
        MacroSettings.Settings s = settings();
        return switch (o) {
            case CHAT_COPY -> s.chatCopy;
            case UPDATE_CHECK -> s.updateCheck;
            case OWN_NAME -> s.showOwnName;
            case PACK_CACHE -> s.packCache;
            case PARTY_CMDS -> s.partyCommands;
            case PARTY_TRANSFER -> s.partyTransfer;
            case PARTY_DUNGEON -> s.partyDungeon;
            case PARTY_DM_INVITE -> s.partyDmInvite;
            case INFINITE_CHAT -> s.infiniteChat;
            case CORPSE -> s.corpseHighlight;
            case IRC -> s.ircEnabled;
            case JOIN_TIP -> s.ircJoinTip;
            case SHAFT_RECEIVE -> s.shaftReceive;
            case SHAFT_BROADCAST -> s.shaftBroadcast;
            case SHAFT_AUTO_INVITE -> s.shaftAutoInvite;
        };
    }

    public static void set(Option o, boolean on) {
        MacroSettings.Settings s = settings();
        switch (o) {
            case IRC -> {
                s.ircEnabled = on;
                XsdChat.setEnabled(on);
                if (!on) channel = false;
            }
            case CHAT_COPY -> s.chatCopy = on;
            case UPDATE_CHECK -> s.updateCheck = on;
            case OWN_NAME -> s.showOwnName = on;
            case PACK_CACHE -> s.packCache = on;
            case PARTY_CMDS -> s.partyCommands = on;
            case PARTY_TRANSFER -> s.partyTransfer = on;
            case PARTY_DUNGEON -> s.partyDungeon = on;
            case PARTY_DM_INVITE -> s.partyDmInvite = on;
            case INFINITE_CHAT -> s.infiniteChat = on;
            case CORPSE -> s.corpseHighlight = on;
            case JOIN_TIP -> s.ircJoinTip = on;
            case SHAFT_RECEIVE -> s.shaftReceive = on;
            case SHAFT_BROADCAST -> s.shaftBroadcast = on;
            case SHAFT_AUTO_INVITE -> s.shaftAutoInvite = on;
        }
        MacroSettings.save(s);
    }

    // ================================================================== channel mode

    /** While on, plain chat (not commands) is sent to XSDChat instead of the server. Not saved. */
    private static boolean channel;

    public static boolean inChannel() {
        return channel;
    }

    static Component setChannel(boolean on) {
        channel = on;
        return on
                ? Component.translatable("macro_mod.xsdc.channel_on").withStyle(ChatFormatting.GREEN)
                : Component.translatable("macro_mod.xsdc.channel_off").withStyle(ChatFormatting.YELLOW);
    }

    /** Sends one chat line to XSDChat; the relay echoes it back, so nothing is printed here. */
    static boolean sendChat(String raw) {
        String msg = raw.trim();
        if (msg.isEmpty()) return false;
        if (msg.length() > 256) msg = msg.substring(0, 256);
        return XsdChat.sendOrWarn("chat", msg);
    }

    /** Dwarven Mines (incl. Glacite Tunnels), Crystal Hollows or a Glacite Mineshaft. */
    public static boolean inMiningArea() {
        return HypixelLocation.inMiningArea();
    }

    /** Inside a dungeon run (not the Dungeon Hub). */
    public static boolean inDungeon() {
        return HypixelLocation.inDungeon();
    }

    public static boolean onHypixel() {
        return HypixelLocation.onHypixel(Minecraft.getInstance());
    }

    /** SkyBlock area from the tab list ("Hub", "Dwarven Mines", …); only read while a feature needs it. */
    public static String area() {
        return HypixelLocation.tabArea();
    }

    public static Component statusText() {
        return switch (XsdChat.state()) {
            case OFF -> Component.translatable("macro_mod.xsdc.state.off").withStyle(ChatFormatting.GRAY);
            case CONNECTING -> Component.translatable("macro_mod.xsdc.state.connecting").withStyle(ChatFormatting.YELLOW);
            case ONLINE -> Component.translatable("macro_mod.xsdc.state.online").withStyle(ChatFormatting.GREEN);
            case RETRYING -> Component.translatable("macro_mod.xsdc.state.retrying").withStyle(ChatFormatting.RED);
        };
    }

    /** Adds or removes a name from the block list; returns the feedback line. */
    static Component toggleBlock(String name) {
        MacroSettings.Settings s = settings();
        List<String> names = new ArrayList<>(Arrays.stream(s.ircBlocked.split("[\\s,]+")).filter(n -> !n.isEmpty()).toList());
        boolean removed = names.removeIf(n -> n.equalsIgnoreCase(name));
        if (!removed) names.add(name);
        s.ircBlocked = String.join(" ", names);
        MacroSettings.save(s);
        return Component.translatable(removed ? "macro_mod.xsdc.unblocked" : "macro_mod.xsdc.blocked", name);
    }

    // ================================================================== commands

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            dispatcher.register(ClientCommands.literal("xsdc")
                    // Bare /xsdc toggles channel mode (like Skydiao): plain chat goes to XSDChat.
                    .executes(ctx -> {
                        if (!settings().ircEnabled) return reply(ctx, Component.translatable("macro_mod.xsdc.disabled"));
                        return reply(ctx, setChannel(!channel));
                    })
                    .then(ClientCommands.argument("message", StringArgumentType.greedyString()).executes(ctx -> {
                        if (!settings().ircEnabled) return reply(ctx, Component.translatable("macro_mod.xsdc.disabled"));
                        return sendChat(StringArgumentType.getString(ctx, "message")) ? 1 : 0;
                    })));

            for (String name : MacroModClient.COMMANDS) dispatcher.register(commandTree(name));
        });
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> commandTree(String name) {
        return ClientCommands.literal(name)
                    .then(ClientCommands.literal("pc")
                            .executes(ctx -> partyReply(PartyCommands.status(Minecraft.getInstance().getUser().getName())))
                            .then(ClientCommands.literal("on").executes(ctx -> { set(Option.PARTY_CMDS, true); return partyReply(PartyCommands.status(Minecraft.getInstance().getUser().getName())); }))
                            .then(ClientCommands.literal("off").executes(ctx -> { set(Option.PARTY_CMDS, false); return partyReply(PartyCommands.status(Minecraft.getInstance().getUser().getName())); }))
                            .then(ClientCommands.literal("ignore").then(ClientCommands.argument("player", StringArgumentType.word())
                                    .executes(ctx -> partyReply(PartyCommands.toggleIgnore(StringArgumentType.getString(ctx, "player")))))))
                    .then(ClientCommands.literal("update")
                            .executes(ctx -> {
                                de.linbei.macro.UpdateChecker.checkNow();
                                return 1;
                            })
                            // The chat button runs this; downloads, verifies and schedules the swap.
                            .then(ClientCommands.literal("install").executes(ctx -> {
                                de.linbei.macro.UpdateInstaller.install();
                                return 1;
                            })))
                    .then(ClientCommands.literal("online").executes(ctx -> {
                        Minecraft mc = ctx.getSource().getClient();
                        mc.execute(() -> Compat.setScreen(mc, new LinbeiScreen(LinbeiScreen.Page.CHAT)));
                        return 1;
                    }))
                    .then(ClientCommands.literal("irc")
                            .then(ClientCommands.literal("on").executes(ctx -> toggle(ctx, true)))
                            .then(ClientCommands.literal("off").executes(ctx -> toggle(ctx, false)))
                            .then(ClientCommands.literal("block").then(ClientCommands.argument("name", StringArgumentType.word())
                                    .executes(ctx -> reply(ctx, toggleBlock(StringArgumentType.getString(ctx, "name")))))))
                    .then(ClientCommands.literal("shaft")
                            .then(ClientCommands.literal("join").then(nameArg(MineshaftShare::requestJoin)))
                            .then(ClientCommands.literal("accept").then(nameArg(MineshaftShare::acceptInvite)))
                            .then(ClientCommands.literal("invite").executes(ctx -> reply(ctx, MineshaftShare.inviteAll())))
                            .then(ClientCommands.literal("broadcast").executes(ctx -> reply(ctx, MineshaftShare.broadcastNow())))
                            .then(ClientCommands.literal("debug").executes(ctx -> {
                                XsdChat.print(MineshaftShare.debugLine());
                                MineshaftCorpses.debug().forEach(XsdChat::print);
                                return 1;
                            })));
    }

    private static int toggle(CommandContext<FabricClientCommandSource> ctx, boolean on) {
        set(Option.IRC, on);
        return reply(ctx, Component.translatable("macro_mod.xsdc.toggled", MacroModClient.onOff(on)));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<FabricClientCommandSource, String> nameArg(
            java.util.function.Function<String, Component> action) {
        return ClientCommands.argument("player", StringArgumentType.word())
                .executes(ctx -> reply(ctx, action.apply(StringArgumentType.getString(ctx, "player"))));
    }

    private static int partyReply(Component msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal("[Party] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(msg));
        }
        return 1;
    }

    private static int reply(CommandContext<FabricClientCommandSource> ctx, Component msg) {
        if (msg.getString().isEmpty()) return 0;
        XsdChat.print(msg);
        return 1;
    }
}
