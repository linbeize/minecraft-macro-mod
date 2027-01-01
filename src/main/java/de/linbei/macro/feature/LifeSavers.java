package de.linbei.macro.feature;

import de.linbei.macro.gui.Draw;
import de.linbei.macro.online.Online;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Bonzo's Mask, Spirit Mask and Phoenix Pet: three seconds of invulnerability, then a cooldown.
 * The three seconds are 60 server ticks; Hypixel sends one ping packet per tick, so they are
 * counted by those and stay right when the server lags.
 */
public final class LifeSavers {
    private static final int SAFE_TICKS = 60;
    private static final long SAFE_MS = SAFE_TICKS * 50L;
    private static final long READY_NOTICE_MS = 3_000;

    private static final Map<ChatRules.LifeSaver, Long> readyAt = new EnumMap<>(ChatRules.LifeSaver.class);
    private static ChatRules.LifeSaver active;
    private static long activeSince;
    private static int activeTicks;

    private LifeSavers() {}

    static void trigger(Minecraft mc, ChatRules.LifeSaver s) {
        long now = System.currentTimeMillis();
        int cooldown = s.cooldownSeconds;
        if (s == ChatRules.LifeSaver.BONZO && mc.player != null) {
            // Shorter with a starred mask or Mage reductions; the item says how long.
            cooldown = ChatRules.cooldown(SkyblockItems.lore(mc.player.getItemBySlot(EquipmentSlot.HEAD)), cooldown);
        }
        readyAt.put(s, now + cooldown * 1000L);
        active = s;
        activeSince = now;
        activeTicks = 0;
        tellParty(mc, s, now);
    }

    /** Ready ones may still be in the map (they are only removed while the timer is on), so compare the times. */
    static int onCooldown(Collection<Long> readyTimes, long now) {
        return (int) readyTimes.stream().filter(at -> at > now).count();
    }

    /** Only in a dungeon run or Kuudra, where the party wants to know. */
    private static void tellParty(Minecraft mc, ChatRules.LifeSaver s, long now) {
        if (!Feature.LIFE_SAVER_PARTY.on() || mc.player == null || !Online.onHypixel()) return;
        if (!Online.inDungeon() && !Online.area().startsWith("Kuudra")) return;
        mc.player.connection.sendCommand("pc " + ChatRules.usedMessage(s, onCooldown(readyAt.values(), now)));
    }

    /** One per server tick on Hypixel. */
    static void onServerTick() {
        if (active != null) activeTicks++;
    }

    public static void reset() {
        readyAt.clear();
        active = null;
    }

    private static Component name(ChatRules.LifeSaver s) {
        return Component.translatable("macro_mod.life_saver." + s.name().toLowerCase(Locale.ROOT));
    }

    static void tick(long now) {
        if (!Feature.LIFE_SAVER.on()) return;
        readyAt.entrySet().removeIf(e -> {
            if (now < e.getValue()) return false;
            Notices.post("life_ready", Notices.Level.COMMON, READY_NOTICE_MS, name(e.getKey()),
                    Component.translatable("macro_mod.life_saver.ready").withStyle(ChatFormatting.GREEN));
            return true;
        });
    }

    /** Emergency notice while nothing can kill you. */
    static Notices.Notice notice(long now) {
        if (active == null || !Feature.LIFE_SAVER.on()) return null;
        long elapsed = now - activeSince;
        // Without ping packets (other servers) fall back to the clock.
        long leftMs = activeTicks > 0 ? (SAFE_TICKS - activeTicks) * 50L : SAFE_MS - elapsed;
        if (leftMs <= 0 || elapsed > 3 * SAFE_MS) {
            active = null;
            return null;
        }
        return new Notices.Notice(Notices.Level.EMERGENCY, name(active),
                Component.translatable("macro_mod.life_saver.safe", String.format(Locale.ROOT, "%.1f", leftMs / 1000f)),
                leftMs / (float) SAFE_MS);
    }

    static void addRows(List<ActiveList.Row> rows, long now) {
        if (!Feature.LIFE_SAVER.on()) return;
        readyAt.forEach((s, at) -> rows.add(new ActiveList.Row(name(s), Component.literal(ChatRules.duration(at - now)), Draw.WARN)));
    }
}
