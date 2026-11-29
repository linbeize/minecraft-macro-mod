package de.linbei.macro.online;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Glacite Mineshaft sharing, wire-compatible with Skydiao's "glacite_mineshaft_share" packets:
 * <ul>
 *   <li>{@code 0} / {@code 2_{"shaft":"AMBE_1","corpses":["LAPIS",...]}} – host announces a shaft</li>
 *   <li>{@code 1_<host>} – a player asks the host to be invited</li>
 *   <li>{@code 100_<player>} – host tells the player they were invited</li>
 *   <li>{@code REJECT_<player>_<reason>} – host refuses</li>
 * </ul>
 * Unlike Skydiao, received packets never run commands on their own: joining and inviting are
 * clickable prompts, and the host's automatic invite flow is an opt-in setting.
 */
public final class MineshaftShare {
    private static final long REQUEST_VALID_MS = 3 * 60_000;
    private static final long DETECT_TIMEOUT_MS = 5_000;

    enum Corpse {
        UMBER(ChatFormatting.GOLD), TUNGSTEN(ChatFormatting.GRAY), LAPIS(ChatFormatting.BLUE);
        final ChatFormatting color;
        Corpse(ChatFormatting c) { color = c; }
    }

    // Shaft codes as shown on the scoreboard (list taken from Skydiao).
    private static final Map<String, String> SHAFTS = new HashMap<>();
    private static final Map<String, ChatFormatting> SHAFT_COLORS = new HashMap<>();
    static {
        shaft("TOPA", ChatFormatting.YELLOW, "Topaz", "1", "2");
        shaft("SAPP", ChatFormatting.AQUA, "Sapphire", "1", "2");
        shaft("AMET", ChatFormatting.DARK_PURPLE, "Amethyst", "1", "2");
        shaft("AMBE", ChatFormatting.GOLD, "Amber", "1", "2");
        shaft("JADE", ChatFormatting.GREEN, "Jade", "1", "2");
        shaft("TITA", ChatFormatting.GRAY, "Titanium", "1");
        shaft("UMBE", ChatFormatting.GOLD, "Umber", "1");
        shaft("TUNG", ChatFormatting.GRAY, "Tungsten", "1");
        shaft("RUBY", ChatFormatting.RED, "Ruby", "1", "2", "C");
        shaft("ONYX", ChatFormatting.DARK_GRAY, "Onyx", "1", "2", "C");
        shaft("AQUA", ChatFormatting.BLUE, "Aquamarine", "1", "2", "C");
        shaft("CITR", ChatFormatting.DARK_RED, "Citrine", "1", "2", "C");
        shaft("PERI", ChatFormatting.DARK_GREEN, "Peridot", "1", "2", "C");
        shaft("JASP", ChatFormatting.LIGHT_PURPLE, "Jasper", "1", "C");
        shaft("OPAL", ChatFormatting.WHITE, "Opal", "1", "C");
        SHAFTS.put("FAIR_1", "Vanguard");
        SHAFT_COLORS.put("FAIR_1", ChatFormatting.WHITE);
        SHAFTS.put("LITT_L", "Littlefoot's Den");
        SHAFT_COLORS.put("LITT_L", ChatFormatting.AQUA);
    }

    private static void shaft(String code, ChatFormatting color, String name, String... variants) {
        for (String v : variants) {
            String id = code + "_" + v;
            SHAFTS.put(id, name + " " + ("C".equals(v) ? "Crystal" : v));
            SHAFT_COLORS.put(id, color);
        }
    }

    // ---- host state
    private static boolean allowShare;
    private static boolean closed;
    private static boolean announced;
    private static String shaftType;
    private static long typeSeenAt;
    private static List<Corpse> lastCorpses = List.of();
    private static final Set<String> pendingInvites = new LinkedHashSet<>();
    /** One-time hints per world: "not connected", "broadcast this shaft?". */
    private static boolean warnedOffline;
    private static boolean offeredManual;
    private static long enteredAt;
    /** When we last joined someone else's party for their shaft (then this shaft isn't ours). */
    private static long lastAcceptAt;

    // ---- joiner state
    private static final Map<String, Long> requested = new HashMap<>();

    private MineshaftShare() {}

    private static MacroSettings.Settings settings() {
        return MacroModClient.settings();
    }

    // ================================================================== events

    /** Call before HypixelLocation resets, so we still know whether we were in a shaft. */
    static void onWorldChanged() {
        if (HypixelLocation.inMineshaft()) {
            allowShare = false;
            pendingInvites.clear();
            Tasks.cancel();
        }
        closed = false;
        announced = false;
        shaftType = null;
        typeSeenAt = 0;
        lastCorpses = List.of();
        warnedOffline = false;
        offeredManual = false;
        enteredAt = 0;
    }

    /** Hypixel has used both wordings for "you spawned a Mineshaft portal". */
    static boolean isPortalMessage(String t) {
        return t.startsWith("MINESHAFT! A Mineshaft portal spawned nearby!")
                || (t.contains("You found a") && t.contains("Mineshaft") && t.contains("portal"));
    }

    static void onChat(String text) {
        if (isPortalMessage(text)) {
            pendingInvites.clear();
            if (settings().shaftBroadcast) {
                allowShare = true;
                XsdChat.print(Component.translatable("macro_mod.shaft.will_broadcast").withStyle(ChatFormatting.GREEN));
            } else {
                allowShare = false;
                XsdChat.print(Component.translatable("macro_mod.shaft.broadcast_off").withStyle(ChatFormatting.GRAY));
            }
        } else if (text.equals("The mineshaft entrance has caved in... it doesn't look like anyone else will be able to get in here.")) {
            closed = true;
        } else if (text.contains("[SkyDiao] [ANNOUNCE] ") && HypixelLocation.inMineshaft()) {
            String announce = text.substring(text.indexOf("[SkyDiao] [ANNOUNCE] ") + 21).trim();
            if (!announce.isEmpty()) {
                XsdChat.print(Component.translatable("macro_mod.shaft.announce", announce).withStyle(ChatFormatting.YELLOW));
            }
        }
    }

    static void tick() {
        if (!HypixelLocation.inMineshaft()) {
            enteredAt = 0;
            return;
        }
        if (enteredAt == 0) enteredAt = System.currentTimeMillis();

        // In a shaft with broadcasting on, but we never saw the portal message (other wording,
        // or chat was missed): offer a manual broadcast once. Could also be someone else's shaft.
        if (!allowShare && settings().shaftBroadcast && !offeredManual && !closed
                && System.currentTimeMillis() - enteredAt > 4_000
                && System.currentTimeMillis() - lastAcceptAt > 5 * 60_000) {
            offeredManual = true;
            Style click = clickRun("/mmacro shaft broadcast", Component.translatable("macro_mod.shaft.manual.hover"));
            XsdChat.print(Component.translatable("macro_mod.shaft.manual").withStyle(ChatFormatting.YELLOW)
                    .append(Component.literal(" ")).append(button("macro_mod.shaft.manual.button", click)));
        }

        if (!allowShare || announced) return;
        if (!XsdChat.online()) {
            if (!warnedOffline) {
                warnedOffline = true;
                XsdChat.print(Component.translatable("macro_mod.shaft.offline").withStyle(ChatFormatting.RED));
            }
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (shaftType == null) {
            shaftType = detectShaft(mc);
            if (shaftType == null) return;
            typeSeenAt = System.currentTimeMillis();
        }
        // Corpses show up in the tab list a moment after joining; wait until two reads agree.
        List<Corpse> corpses = readCorpses(mc);
        boolean stable = !corpses.isEmpty() && corpses.equals(lastCorpses);
        lastCorpses = corpses;
        if (!stable && !"FAIR_1".equals(shaftType) && System.currentTimeMillis() - typeSeenAt < DETECT_TIMEOUT_MS) return;

        JsonObject o = new JsonObject();
        o.addProperty("shaft", shaftType);
        JsonArray arr = new JsonArray();
        for (Corpse c : corpses) arr.add(c.name());
        o.add("corpses", arr);
        if (XsdChat.sendOrWarn("glacite_mineshaft_share", "2_" + o)) {
            announced = true;
            showOwnBanner(mc, corpses);
        }
    }

    /** Same framed style as others' shares, so you can see your own went out. */
    private static void showOwnBanner(Minecraft mc, List<Corpse> corpses) {
        if (mc.player == null) return;
        Map<Corpse, Integer> count = new EnumMap<>(Corpse.class);
        corpses.forEach(c -> count.merge(c, 1, Integer::sum));
        MutableComponent corpseText = Component.empty();
        count.forEach((c, n) -> corpseText.append(Component.literal(n + " " + c.name() + " ").withStyle(c.color)));

        mc.player.sendSystemMessage(Component.empty());
        mc.player.sendSystemMessage(Component.literal("━━━━━━━━ ").withStyle(ChatFormatting.GREEN)
                .append(Component.translatable("macro_mod.shaft.own_banner").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" ━━━━━━━━").withStyle(ChatFormatting.GREEN)));
        mc.player.sendSystemMessage(Component.literal("  ")
                .append(Component.translatable("macro_mod.shaft.broadcasted", shaftLabel(shaftType))
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)));
        if (!count.isEmpty()) {
            mc.player.sendSystemMessage(Component.literal("  ")
                    .append(Component.translatable("macro_mod.shaft.corpses").withStyle(ChatFormatting.GREEN)).append(corpseText));
        }
        mc.player.sendSystemMessage(Component.literal("  ").append(Component.translatable(
                settings().shaftAutoInvite ? "macro_mod.shaft.own_hint_auto" : "macro_mod.shaft.own_hint").withStyle(ChatFormatting.GRAY)));
        mc.player.sendSystemMessage(Component.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━").withStyle(ChatFormatting.GREEN));
        mc.player.sendSystemMessage(Component.empty());
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.2f));
    }

    /** Host: share the current shaft now (when the portal message wasn't recognised). */
    public static Component broadcastNow() {
        if (!HypixelLocation.inMineshaft()) return Component.translatable("macro_mod.shaft.not_in_shaft");
        if (!XsdChat.online()) return Component.translatable("macro_mod.xsdc.not_connected");
        if (closed) return Component.translatable("macro_mod.shaft.closed");
        allowShare = true;
        announced = false;
        shaftType = null;
        lastCorpses = List.of();
        return Component.translatable("macro_mod.shaft.will_broadcast_now");
    }

    /** One line of host-side state for /mmacro shaft debug. */
    static Component debugLine() {
        return Component.literal("host: broadcastSetting=" + settings().shaftBroadcast + " ircOnline=" + XsdChat.online()
                + " allowShare=" + allowShare + " announced=" + announced + " closed=" + closed
                + " shaftType=" + shaftType + " pendingInvites=" + pendingInvites.size());
    }

    // ================================================================== packets

    static void onPacket(XsdChat.Packet p) {
        String sender = p.sender();
        String msg = p.message();
        String me = Minecraft.getInstance().getUser().getName();
        if (!XsdChat.isValidName(sender) || sender.equalsIgnoreCase(me)) return;

        if (msg.equals("0") || msg.startsWith("2_")) {
            if (settings().shaftReceive) showAnnouncement(sender, msg.startsWith("2_") ? msg.substring(2) : null);
        } else if (msg.equalsIgnoreCase("1_" + me)) {
            onJoinRequest(sender);
        } else if (msg.regionMatches(true, 0, "REJECT_" + me + "_", 0, me.length() + 8)) {
            XsdChat.print(Component.translatable("macro_mod.shaft.rejected", sender,
                    XsdChat.clean(msg.substring(me.length() + 8))).withStyle(ChatFormatting.RED));
        } else if (msg.equalsIgnoreCase("100_" + me)) {
            // Only a host we asked (by clicking "Ask to join") in the last few minutes; one use.
            Long at = requested.remove(sender.toLowerCase());
            if (at == null || System.currentTimeMillis() - at > REQUEST_VALID_MS) return;
            XsdChat.print(Component.translatable("macro_mod.shaft.invited", sender).withStyle(ChatFormatting.GREEN));
            // Clicking "Ask to join" was the consent: accept right away (/p leave, /p join host).
            XsdChat.print(acceptInvite(sender).copy().withStyle(ChatFormatting.GRAY));
        }
    }

    private static void showAnnouncement(String host, String json) {
        String type = null;
        Map<Corpse, Integer> corpses = new EnumMap<>(Corpse.class);
        if (json != null) {
            try {
                JsonObject o = JsonParser.parseString(json).getAsJsonObject();
                String t = o.get("shaft").getAsString();
                if (SHAFTS.containsKey(t)) type = t;
                if (o.has("corpses")) {
                    for (JsonElement e : o.getAsJsonArray("corpses")) {
                        try {
                            corpses.merge(Corpse.valueOf(e.getAsString()), 1, Integer::sum);
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }

        MutableComponent corpseText = Component.empty();
        corpses.forEach((c, n) -> corpseText.append(Component.literal(n + " " + c.name() + " ").withStyle(c.color)));

        MutableComponent hover = Component.translatable("macro_mod.shaft.join.hover");
        if (!corpses.isEmpty()) hover = Component.translatable("macro_mod.shaft.corpses").append(corpseText).append("\n\n").append(hover);
        Style click = clickRun("/mmacro shaft join " + host, hover);

        Component shaft = type == null ? Component.literal("Glacite").withStyle(ChatFormatting.AQUA) : shaftLabel(type);

        // A framed, fully clickable block so it stands out from normal chat.
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Component rule = Component.literal("━━━━━━━━━━━━━━━━━━━━━━━━━━━━").withStyle(ChatFormatting.AQUA);
        mc.player.sendSystemMessage(Component.empty());
        mc.player.sendSystemMessage(Component.literal("━━━━━━━━ ").withStyle(ChatFormatting.AQUA)
                .append(Component.translatable("macro_mod.shaft.banner").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" ━━━━━━━━").withStyle(ChatFormatting.AQUA)).withStyle(click));
        mc.player.sendSystemMessage(Component.literal("  ")
                .append(Component.translatable("macro_mod.shaft.available", Component.literal(host).withStyle(ChatFormatting.YELLOW), shaft)
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD))
                .withStyle(click));
        if (!corpses.isEmpty()) {
            mc.player.sendSystemMessage(Component.literal("  ")
                    .append(Component.translatable("macro_mod.shaft.corpses").withStyle(ChatFormatting.GREEN)).append(corpseText)
                    .withStyle(click));
        }
        mc.player.sendSystemMessage(Component.literal("  ").append(button("macro_mod.shaft.join.button", click))
                .append(Component.literal("  ")).append(Component.translatable("macro_mod.shaft.banner_hint").withStyle(ChatFormatting.GRAY))
                .withStyle(click));
        mc.player.sendSystemMessage(rule.copy().withStyle(click));
        mc.player.sendSystemMessage(Component.empty());

        // Sound + on-screen title, in case chat is busy or hidden.
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.5f));
        showTitle(mc, Component.translatable("macro_mod.shaft.banner").withStyle(ChatFormatting.GOLD),
                Component.translatable("macro_mod.shaft.available", Component.literal(host).withStyle(ChatFormatting.YELLOW), shaft)
                        .withStyle(ChatFormatting.GREEN));
    }

    /**
     * Shows a title like the server's /title does: the title fields on Gui moved after 26.1, but
     * the vanilla title packets and their client handlers are the same in every version.
     */
    private static void showTitle(Minecraft mc, Component title, Component subtitle) {
        var conn = mc.getConnection();
        if (conn == null) return;
        new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(5, 50, 15).handle(conn);
        new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(subtitle).handle(conn);
        new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(title).handle(conn);
    }

    private static void onJoinRequest(String player) {
        String me = Minecraft.getInstance().getUser().getName();
        if (closed) {
            XsdChat.send(XsdChat.packet("glacite_mineshaft_share", "REJECT_" + player + "_" + me + ": Mineshaft entrance has caved in", true));
            return;
        }
        if (!allowShare) {
            XsdChat.send(XsdChat.packet("glacite_mineshaft_share", "REJECT_" + player + "_" + me + ": not sharing a Mineshaft right now", true));
            return;
        }
        pendingInvites.add(player);
        if (settings().shaftAutoInvite) {
            XsdChat.print(Component.translatable("macro_mod.shaft.request_auto", player).withStyle(ChatFormatting.GREEN));
            if (!Tasks.busy()) startInviteFlow();
        } else {
            Style click = clickRun("/mmacro shaft invite", Component.translatable("macro_mod.shaft.invite.hover"));
            XsdChat.print(Component.translatable("macro_mod.shaft.request", player, pendingInvites.size()).withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(" ")).append(button("macro_mod.shaft.invite.button", click)));
        }
    }

    // ================================================================== commands

    /** Joiner: ask the host for an invite. */
    public static Component requestJoin(String host) {
        if (!XsdChat.isValidName(host)) return Component.translatable("macro_mod.shaft.bad_name");
        if (!XsdChat.sendOrWarn("glacite_mineshaft_share", "1_" + host)) return Component.empty();
        requested.put(host.toLowerCase(), System.currentTimeMillis());
        return Component.translatable("macro_mod.shaft.requested", host);
    }

    /** Joiner: leave the current party and join the host's (after the host invited us). */
    public static Component acceptInvite(String host) {
        if (!XsdChat.isValidName(host)) return Component.translatable("macro_mod.shaft.bad_name");
        if (Tasks.busy()) return Component.translatable("macro_mod.shaft.busy");
        Tasks.run(new Tasks.Step(0, () -> Tasks.command("p leave")),
                new Tasks.Step(1000, () -> Tasks.command("p join " + host)));
        lastAcceptAt = System.currentTimeMillis();
        return Component.translatable("macro_mod.shaft.joining", host);
    }

    /** Host: invite everyone who asked, warp them in, disband. */
    public static Component inviteAll() {
        if (!HypixelLocation.inMineshaft()) return Component.translatable("macro_mod.shaft.not_in_shaft");
        if (pendingInvites.isEmpty()) return Component.translatable("macro_mod.shaft.no_requests");
        if (Tasks.busy()) return Component.translatable("macro_mod.shaft.busy");
        int n = pendingInvites.size();
        startInviteFlow();
        return Component.translatable("macro_mod.shaft.inviting", n);
    }

    private static void startInviteFlow() {
        List<String> players = new ArrayList<>(pendingInvites);
        pendingInvites.clear();
        if (players.isEmpty()) return;

        List<Tasks.Step> steps = new ArrayList<>();
        steps.add(new Tasks.Step(0, () -> Tasks.command("p leave")));
        for (int i = 0; i < players.size(); i += 5) {
            List<String> batch = players.subList(i, Math.min(players.size(), i + 5));
            steps.add(new Tasks.Step(i == 0 ? 1000 : 1600, () -> {
                if (!Tasks.command("p invite " + String.join(" ", batch))) return false;
                for (String p : batch) XsdChat.send(XsdChat.packet("glacite_mineshaft_share", "100_" + p, true));
                return true;
            }));
        }
        // Give them time to accept, then warp twice (stragglers) and hand the party back.
        steps.add(new Tasks.Step(3300, () -> HypixelLocation.inMineshaft() && Tasks.command("p warp")));
        steps.add(new Tasks.Step(5500, () -> HypixelLocation.inMineshaft() && Tasks.command("p warp")));
        steps.add(new Tasks.Step(1500, () -> {
            Tasks.command("p disband");
            // More requests may have arrived meanwhile.
            if (settings().shaftAutoInvite && !pendingInvites.isEmpty() && !closed) {
                Minecraft.getInstance().execute(MineshaftShare::startInviteFlow);
            }
            return true;
        }));
        Tasks.run(steps.toArray(Tasks.Step[]::new));
    }

    // ================================================================== reading the game

    static String detectShaft(Minecraft mc) {
        for (String line : scoreboardLines(mc)) {
            for (String id : SHAFTS.keySet()) {
                if (line.contains(id)) return id;
            }
        }
        return null;
    }

    static List<String> scoreboardLines(Minecraft mc) {
        List<String> out = new ArrayList<>();
        if (mc.level == null) return out;
        Scoreboard sb = mc.level.getScoreboard();
        Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
        if (obj == null) return out;
        for (PlayerScoreEntry e : sb.listPlayerScores(obj)) {
            if (e.isHidden()) continue;
            PlayerTeam team = sb.getPlayersTeam(e.owner());
            String s = PlayerTeam.formatNameForTeam(team, e.ownerName()).getString();
            out.add(XsdChat.clean(s));
        }
        return out;
    }

    /** Every corpse in the shaft, from the tab list (one "Lapis:" / "Umber:" / "Tungsten:" line each). */
    static List<Corpse> readCorpses(Minecraft mc) {
        List<Corpse> out = new ArrayList<>();
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return out;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            Component c = info.getTabListDisplayName();
            if (c == null) continue;
            String line = c.getString();
            if (line.contains("Tungsten:")) out.add(Corpse.TUNGSTEN);
            else if (line.contains("Lapis:")) out.add(Corpse.LAPIS);
            else if (line.contains("Umber:")) out.add(Corpse.UMBER);
        }
        out.sort(null);
        return out;
    }

    // ================================================================== helpers

    private static Component shaftLabel(String id) {
        return Component.literal(SHAFTS.getOrDefault(id, id)).withStyle(SHAFT_COLORS.getOrDefault(id, ChatFormatting.AQUA));
    }

    private static Style clickRun(String command, Component hover) {
        return Style.EMPTY.withClickEvent(new ClickEvent.RunCommand(command)).withHoverEvent(new HoverEvent.ShowText(hover));
    }

    private static MutableComponent button(String key, Style click) {
        return Component.literal("[").append(Component.translatable(key)).append("]")
                .withStyle(click.withColor(ChatFormatting.YELLOW).withBold(true));
    }
}
