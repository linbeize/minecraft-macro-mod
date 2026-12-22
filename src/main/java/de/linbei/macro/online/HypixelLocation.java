package de.linbei.macro.online;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.Set;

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

    /** SkyBlock tab list "Area: Dwarven Mines" → "Dwarven Mines" (empty when not shown). */
    private static volatile String tabArea = "";

    static String tabArea() {
        return tabArea;
    }

    private static final Set<String> MINING_MODES = Set.of("mining_3", "crystal_hollows", "mineshaft");
    private static final Set<String> MINING_AREAS = Set.of("Dwarven Mines", "Crystal Hollows", "Glacite Mineshafts");

    /** Sidebar shows "The Catacombs (F7)" etc.: inside a dungeon run (not the Dungeon Hub). */
    private static volatile boolean sidebarDungeon;

    /** Inside a dungeon run: /locraw mode "dungeon" (the hub is "dungeon_hub"), tab area, or the sidebar. */
    static boolean inDungeon() {
        return "dungeon".equals(mode) || "Dungeon".equalsIgnoreCase(tabArea) || sidebarDungeon;
    }

    /** Dwarven Mines (incl. Glacite Tunnels), Crystal Hollows or a Glacite Mineshaft. */
    static boolean inMiningArea() {
        return MINING_MODES.contains(mode) || MINING_AREAS.contains(tabArea) || sidebarMineshaft;
    }

    private static String readTabArea(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return "";
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            Component c = info.getTabListDisplayName();
            if (c == null) continue;
            String line = XsdChat.clean(c.getString()).trim();
            if (line.startsWith("Area: ")) return line.substring(6).trim();
            if (line.startsWith("Dungeon: ")) return "Dungeon"; // inside a run, instead of "Area:"
        }
        return "";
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
        sidebarDungeon = false;
        tabArea = "";
        sidebarTimer = 0;
        askAt = System.currentTimeMillis() + ASK_DELAY_MS;
    }

    /**
     * {@code needed}: a feature needs the exact mode, so ask with /locraw. {@code scan}: reading
     * the tab list and sidebar is enough.
     */
    static void tick(boolean needed, boolean scan) {
        if ((needed || scan) && ++sidebarTimer >= 20) {
            sidebarTimer = 0;
            Minecraft mc = Minecraft.getInstance();
            sidebarMineshaft = MineshaftShare.detectShaft(mc) != null
                    || MineshaftShare.scoreboardLines(mc).stream().anyMatch(l -> l.contains("Glacite Mineshafts"));
            sidebarDungeon = MineshaftShare.scoreboardLines(mc).stream().anyMatch(l -> l.contains("The Catacombs"));
            tabArea = readTabArea(mc);
        }
        if (askAt == 0 || System.currentTimeMillis() < askAt) return;
        askAt = 0;
        Minecraft mc = Minecraft.getInstance();
        if (!needed || mc.player == null || !onHypixel(mc)) return;
        askedAt = System.currentTimeMillis();
        mc.player.connection.sendCommand("locraw");
    }

    /** By address, or by what the server calls itself (when playing through a proxy). */
    static boolean onHypixel(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        if (server != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel")) return true;
        ClientPacketListener conn = mc.getConnection();
        String brand = conn == null ? null : conn.serverBrand();
        return brand != null && brand.startsWith("Hypixel");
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
