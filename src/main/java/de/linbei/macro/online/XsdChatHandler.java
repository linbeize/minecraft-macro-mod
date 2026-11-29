package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;

import java.util.Arrays;
import java.util.Locale;

/** Handles packets from the relay, on the client thread. */
final class XsdChatHandler {
    private XsdChatHandler() {}

    static void handle(XsdChat.Packet p) {
        MacroSettings.Settings s = MacroModClient.settings();
        if (isBlocked(s, p.sender())) return;

        switch (p.type()) {
            case "chat" -> chat(p);
            case "system" -> XsdChat.print(Component.literal("[SYSTEM] ").withStyle(ChatFormatting.RED)
                    .append(Component.literal(XsdChat.clean(p.message())).withStyle(ChatFormatting.WHITE)));
            case "join" -> {
                if (s.ircJoinTip) XsdChat.print(Component.literal("[+] ").withStyle(ChatFormatting.GRAY)
                        .append(name(p, ChatFormatting.AQUA)));
            }
            case "leave" -> {
                if (s.ircJoinTip) XsdChat.print(Component.literal("[-] ").withStyle(ChatFormatting.GRAY)
                        .append(name(p, ChatFormatting.RED)));
            }
            case "glacite_mineshaft_share" -> MineshaftShare.onPacket(p);
            default -> {
                // Other Skydiao features (party finder, music, skins, ...) are not supported.
            }
        }
    }

    private static void chat(XsdChat.Packet p) {
        String msg = XsdChat.clean(p.message());
        String sender = XsdChat.clean(p.sender());
        Style style = Style.EMPTY
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("macro_mod.xsdc.click_mention", sender)))
                .withClickEvent(new ClickEvent.SuggestCommand("/xsdc @" + sender + " "));
        XsdChat.print(name(p, ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(msg).withStyle(ChatFormatting.WHITE))
                .withStyle(style));

        Minecraft mc = Minecraft.getInstance();
        String me = mc.getUser().getName().toLowerCase(Locale.ROOT);
        boolean offline = p.rank().contains("[离线]");
        if (!offline && !sender.equalsIgnoreCase(me) && msg.toLowerCase(Locale.ROOT).contains("@" + me)) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0f));
            XsdChat.print(Component.translatable("macro_mod.xsdc.mentioned", sender).withStyle(ChatFormatting.YELLOW));
        }
    }

    /** "[rank] name" with remote formatting removed. */
    private static MutableComponent name(XsdChat.Packet p, ChatFormatting color) {
        String rank = XsdChat.clean(p.rank()).trim();
        MutableComponent c = Component.empty();
        if (!rank.isEmpty()) c.append(Component.literal(rank + " ").withStyle(ChatFormatting.GOLD));
        return c.append(Component.literal(XsdChat.clean(p.sender())).withStyle(color));
    }

    static boolean isBlocked(MacroSettings.Settings s, String sender) {
        if (sender == null || sender.isEmpty()) return false;
        return Arrays.stream(s.ircBlocked.split("[\\s,]+")).anyMatch(n -> !n.isEmpty() && n.equalsIgnoreCase(sender));
    }
}
