package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.feature.Feature;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Real round-trip ping. The latency in the tab list is not the real one on Hypixel (it shows a
 * constant 1 ms), so this sends vanilla ping requests, like the F3 ping chart does, and times the
 * answers. Sends {@link #COUNT} requests, waits for the replies, then answers in party chat with
 * the average.
 */
public final class PingMeter {
    private static final int COUNT = 3;
    private static final long SPACING_MS = 250;
    private static final long TIMEOUT_MS = 3_000;

    /** Request timestamps we sent and haven't had an answer for (Util.getMillis() values). */
    private static final Set<Long> outstanding = new HashSet<>();
    private static final List<Long> samples = new ArrayList<>();
    private static boolean measuring;
    private static long startedAt;
    private static int sent;
    private static String requestedBy = "";

    // ---- one request every few seconds while the ping is shown on the HUD
    private static final long HUD_EVERY_MS = 2_000;
    private static final int HUD_KEEP = 3;
    private static final Object HUD_LOCK = new Object();
    private static final Deque<Long> hudSamples = new ArrayDeque<>();
    private static Object hudConnection;
    /** The request still waiting for its answer, or -1. */
    private static long hudSent = -1;
    private static long hudNextAt;

    private PingMeter() {}

    /** Ping for the HUD in ms (average of the last few), or -1 while it is not known. */
    public static int current() {
        synchronized (HUD_LOCK) {
            if (hudSamples.isEmpty()) return -1;
            long shown = Math.round(hudSamples.stream().mapToLong(Long::longValue).average().orElse(0));
            // An answer that takes longer than that is already the better number.
            return (int) (hudSent < 0 ? shown : Math.max(shown, Util.getMillis() - hudSent));
        }
    }

    private static void hudTick(Minecraft mc) {
        Object connection = mc.getConnection();
        long now = Util.getMillis(), request;
        synchronized (HUD_LOCK) {
            if (connection != hudConnection || !Feature.HUD_PING.on()) {
                hudConnection = connection;
                hudSamples.clear();
                hudSent = -1;
            }
            if (connection == null || mc.player == null || !Feature.HUD_PING.on() || mc.hasSingleplayerServer()) return;
            if (now < hudNextAt || hudSent >= 0 && now - hudSent < 10_000) return;
            hudNextAt = now + HUD_EVERY_MS;
            hudSent = request = now;
        }
        mc.getConnection().getConnection().send(new ServerboundPingRequestPacket(request));
    }

    /** Starts a measurement whose result is sent to party chat. Ignored while one is running. */
    static void measureForParty(String sender) {
        if (measuring) return;
        measuring = true;
        startedAt = System.currentTimeMillis();
        sent = 0;
        requestedBy = sender;
        samples.clear();
        outstanding.clear();
    }

    /** Called from the pong mixin for every pong. Vanilla's own handling still runs afterwards. */
    public static void onPong(long echoedTime) {
        synchronized (HUD_LOCK) {
            if (echoedTime == hudSent) {
                hudSent = -1;
                hudSamples.addLast(Math.max(0, Util.getMillis() - echoedTime));
                while (hudSamples.size() > HUD_KEEP) hudSamples.removeFirst();
            }
        }
        if (!outstanding.remove(echoedTime)) return; // an F3 chart ping, not ours
        samples.add(Math.max(0, Util.getMillis() - echoedTime));
    }

    /** Called every client tick. */
    static void tick(Minecraft mc) {
        hudTick(mc);
        if (!measuring) return;
        long elapsed = System.currentTimeMillis() - startedAt;
        if (mc.getConnection() == null || mc.player == null) {
            measuring = false;
            return;
        }
        if (sent < COUNT && elapsed >= sent * SPACING_MS) {
            long t = Util.getMillis();
            outstanding.add(t);
            mc.getConnection().getConnection().send(new ServerboundPingRequestPacket(t));
            sent++;
        }
        boolean done = samples.size() >= COUNT;
        if (!done && elapsed < TIMEOUT_MS) return;

        measuring = false;
        outstanding.clear();
        if (samples.isEmpty()) {
            mc.player.sendSystemMessage(MacroModClient.prefix()
                    .append(Component.translatable("macro_mod.pc.ping_failed").withStyle(ChatFormatting.RED)));
            return;
        }
        mc.player.sendSystemMessage(MacroModClient.prefix()
                .append(Component.translatable("macro_mod.pc.running", "/pc Ping", requestedBy).withStyle(ChatFormatting.GRAY)));
        mc.player.connection.sendCommand("pc " + format(samples));
    }

    /** "Ping: 43ms" from the average of the samples (rounded). */
    static String format(List<Long> ms) {
        double avg = ms.stream().mapToLong(Long::longValue).average().orElse(0);
        return String.format(Locale.ROOT, "Ping: %dms", Math.round(avg));
    }
}
