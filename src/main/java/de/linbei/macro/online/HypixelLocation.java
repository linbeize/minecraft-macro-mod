package de.linbei.macro.online;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;

import java.util.Locale;

/**
 * Where the player is on Hypixel, from /locraw (e.g. {"gametype":"SKYBLOCK","mode":"mineshaft"}).
 * Asked once per world change, only while a feature needs it; the reply is hidden from chat.
 */
final class HypixelLocation {
    private static final long ASK_DELAY_MS = 2_500;
    private static final long REPLY_WINDOW_MS = 10_000;

    private static volatile String gameType = "";
    private static volatile String mode = "";
    private static long askAt;
    private static long askedAt;

    private HypixelLocation() {}

    static String mode() {
        return mode;
    }

    /** Sidebar says "Glacite Mineshafts" or shows a shaft code (e.g. "CITR_1"); fallback for /locraw. */
    private static volatile boolean sidebarMineshaft;
    private static int sidebarTimer;

    static boolean inMineshaft() {
        return "mineshaft".equals(mode) || sidebarMineshaft;
    }

    static boolean sidebarSaysMineshaft() {
        return sidebarMineshaft;
    }

    static String gameType() {
        return gameType;
    }

    static boolean inSkyblock() {
        return "SKYBLOCK".equals(gameType);
    }

    static void onWorldChanged() {
        gameType = "";
        mode = "";
        sidebarMineshaft = false;
        sidebarTimer = 0;
        askAt = System.currentTimeMillis() + ASK_DELAY_MS;
    }

    static void tick(boolean needed) {
        if (needed && ++sidebarTimer >= 20) {
            sidebarTimer = 0;
            Minecraft mc = Minecraft.getInstance();
            sidebarMineshaft = MineshaftShare.detectShaft(mc) != null
                    || MineshaftShare.scoreboardLines(mc).stream().anyMatch(l -> l.contains("Glacite Mineshafts"));
        }
        if (askAt == 0 || System.currentTimeMillis() < askAt) return;
        askAt = 0;
        Minecraft mc = Minecraft.getInstance();
        if (!needed || mc.player == null || !onHypixel(mc)) return;
        askedAt = System.currentTimeMillis();
        mc.player.connection.sendCommand("locraw");
    }

    private static boolean onHypixel(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        return server != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel");
    }

    /** Returns true if the chat line was our /locraw reply (and should be hidden). */
    static boolean onChat(String text) {
        if (askedAt == 0 || System.currentTimeMillis() - askedAt > REPLY_WINDOW_MS) return false;
        String t = text.trim();
        if (!t.startsWith("{") || !t.contains("\"server\"")) return false;
        try {
            JsonObject o = JsonParser.parseString(t).getAsJsonObject();
            gameType = o.has("gametype") ? o.get("gametype").getAsString() : "";
            mode = o.has("mode") ? o.get("mode").getAsString() : "";
        } catch (Exception e) {
            return false;
        }
        askedAt = 0;
        return true;
    }
}
