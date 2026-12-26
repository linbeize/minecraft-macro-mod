package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Party chat commands, like SkyHanni's (own implementation): party members type e.g. "!warp" in
 * party chat and, if you lead the party, your client runs the matching /p command.
 * <pre>
 *   !pt !ptme !transfer   -> /p transfer &lt;sender&gt;   (leader only)
 *   !w !pw !warp !warpus  -> /p warp                 (leader only, 5 s cooldown)
 *   !allinv !allinvite    -> /p settings allinvite   (leader only, 2 s cooldown)
 *   !inv !invite &lt;name&gt;  -> /p invite &lt;name&gt;       (leader only)
 *   private message !inv  -> /p invite &lt;sender&gt;     (10 s per player)
 *   !f1-!f7 !m1-!m7 !e    -> /joininstance &lt;dungeon floor&gt; (leader only, not during a run)
 *   !ping                 -> your ping in party chat (3 s cooldown)
 *   !tps                  -> server TPS in party chat (3 s cooldown)
 * </pre>
 * "." and "?" work as prefixes too. Your own messages only trigger
 * some of them (see selfTriggerable); ignored players
 * (/linbei pc ignore) are skipped.
 */
public final class PartyCommands {
    enum Action { TRANSFER, WARP, ALLINVITE, PING, TPS, INVITE, DUNGEON }

    /** {@code data} is the Hypixel instance id for DUNGEON, unused otherwise. */
    record Spec(Action action, boolean leaderOnly, long cooldownMs, String data) {
        Spec(Action action, boolean leaderOnly, long cooldownMs) {
            this(action, leaderOnly, cooldownMs, null);
        }
    }

    private static final String[] FLOOR_WORDS = {"ENTRANCE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN"};

    private static final Map<String, Spec> COMMANDS = Map.ofEntries(
            Map.entry("pt", new Spec(Action.TRANSFER, true, 0)),
            Map.entry("ptme", new Spec(Action.TRANSFER, true, 0)),
            Map.entry("transfer", new Spec(Action.TRANSFER, true, 0)),
            Map.entry("w", new Spec(Action.WARP, true, 5_000)),
            Map.entry("pw", new Spec(Action.WARP, true, 5_000)),
            Map.entry("warp", new Spec(Action.WARP, true, 5_000)),
            Map.entry("warpus", new Spec(Action.WARP, true, 5_000)),
            Map.entry("inv", new Spec(Action.INVITE, true, 1_000)),
            Map.entry("invite", new Spec(Action.INVITE, true, 1_000)),
            Map.entry("allinv", new Spec(Action.ALLINVITE, true, 2_000)),
            Map.entry("allinvite", new Spec(Action.ALLINVITE, true, 2_000)),
            Map.entry("ping", new Spec(Action.PING, false, 3_000)),
            Map.entry("tps", new Spec(Action.TPS, false, 3_000)));

    /** "Party > [MVP+] Name: message" (formatting already stripped). */
    private static final Pattern PARTY_CHAT = Pattern.compile("^Party > (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16})[^:]*: (.*)$");
    /** Private message to you: "From [MVP+] Name: message". */
    private static final Pattern DIRECT_MESSAGE = Pattern.compile("^From (?:\\[[^\\]]+\\] )*([A-Za-z0-9_]{1,16})[^:]*: (.*)$");
    private static final Pattern MC_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    /** Per player, so one person can't keep asking for invites. */
    private static final long DM_INVITE_COOLDOWN_MS = 10_000;
    private static final Map<String, Long> lastDmInvite = new java.util.HashMap<>();

    // ---- leader tracking (Hypixel system messages, formatting stripped)
    private static final Pattern JOINED_THEIRS = Pattern.compile("^You have joined (.+?)'s? party!$");
    private static final Pattern LEADER_LINE = Pattern.compile("^Party Leader: (.+?)(?: ●.*)?$");
    private static final Pattern TRANSFERRED = Pattern.compile("^The party was transferred to (.+?) (?:by|because) ");
    private static final Pattern SOMEONE_JOINED = Pattern.compile("^(.+?) joined the party\\.$");
    private static final Pattern FINDER_JOINED = Pattern.compile("^Party Finder > .+ joined the (?:dungeon )?group!");
    private static final Pattern PARTY_GONE = Pattern.compile(
            "^(?:.+ has disbanded the party!|You left the party\\.|You have been kicked from the party by .*"
                    + "|The party was disbanded because .*|You are not (?:currently in a party|in a party right now)\\.)$");
    private static final Pattern NOT_LEADER = Pattern.compile("^You are not (?:this party's|the party) leader!?$");

    private static final Pattern NOT_IN_PARTY = Pattern.compile("^You are not (?:currently in a party|in a party right now)\\.$");
    /** The lines /p list prints (dashes, "Party Members (3)", "Party Leader: ...", moderators, members). */
    private static final Pattern LIST_LINE = Pattern.compile("^(?:-{10,}|Party (?:Members|Leader|Moderators)\\b.*)$");

    /** Party leader's name; null = unknown / no party. */
    private static String leader;
    /**
     * The leader is known from an explicit message (/p list, "You have joined X's party!", a
     * leader transfer), not guessed. Commands that must never run for a non-leader need this.
     */
    private static boolean leaderConfirmed;
    /** We know we're in a party led by someone else, but not who (from a "not leader" reply). */
    private static boolean knownNotLeader;

    // ---- verifying leadership with /p list before a dungeon command
    private static final long VERIFY_TIMEOUT_MS = 4_000;

    /** A command waiting for the answer to /p list. */
    private record Pending(String sender, Spec spec, String message, long deadline) {}

    private static Pending pending;
    /** While set, the /p list reply is hidden from chat (we asked for it, not you). */
    private static long hideUntil;

    /** The score of this dungeon run was shown: it is over, although we are still inside. */
    private static boolean runOver;

    private static final long[] lastRun = new long[Action.values().length];

    // ---- TPS from game time over the last ~10 s
    private static final Deque<long[]> tpsSamples = new ArrayDeque<>();
    private static long lastSampleAt;

    private PartyCommands() {}

    record PartyMessage(String sender, String message) {}

    static PartyMessage parsePartyChat(String text) {
        Matcher m = PARTY_CHAT.matcher(text);
        return m.matches() ? new PartyMessage(m.group(1), m.group(2).trim()) : null;
    }

    static PartyMessage parseDirectMessage(String text) {
        Matcher m = DIRECT_MESSAGE.matcher(text);
        return m.matches() ? new PartyMessage(m.group(1), m.group(2).trim()) : null;
    }

    /** "!invite Steve" -> "Steve"; null when missing or not a valid player name. */
    static String argument(String message) {
        String[] parts = message.trim().split("\\s+");
        return parts.length >= 2 && MC_NAME.matcher(parts[1]).matches() ? parts[1] : null;
    }

    /** A private message asking for an invite: "!inv" / "!invite" (any of ! . ?). */
    static boolean isInviteRequest(String message) {
        Spec spec = match(message);
        return spec != null && spec.action() == Action.INVITE;
    }

    /** "!warp now" -> spec for "warp"; null if not a party command. */
    static Spec match(String message) {
        if (message.length() < 2 || ".!?".indexOf(message.charAt(0)) < 0) return null;
        String label = message.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        Spec spec = COMMANDS.get(label);
        if (spec != null) return spec;
        String instance = dungeonInstance(label);
        return instance == null ? null : new Spec(Action.DUNGEON, true, 3_000, instance);
    }

    /**
     * "f7" -> CATACOMBS_FLOOR_SEVEN, "m3" -> MASTER_CATACOMBS_FLOOR_THREE, "f0" / "e" -> the entrance.
     * Only these exact labels; nothing from the chat message is ever put into the command.
     */
    static String dungeonInstance(String label) {
        if (label.equals("e") || label.equals("entrance") || label.equals("f0")) return "CATACOMBS_ENTRANCE";
        if (label.length() != 2 || (label.charAt(0) != 'f' && label.charAt(0) != 'm')) return null;
        int floor = label.charAt(1) - '0';
        if (floor < 1 || floor > 7) return null;
        return (label.charAt(0) == 'm' ? "MASTER_CATACOMBS_FLOOR_" : "CATACOMBS_FLOOR_") + FLOOR_WORDS[floor];
    }

    /** Commands your own party-chat message may trigger (you are the one asking). */
    static boolean selfTriggerable(Action action) {
        return action == Action.ALLINVITE || action == Action.PING || action == Action.TPS || action == Action.DUNGEON;
    }

    /** Last word of "[MVP+] Name" -> "Name". */
    static String plainName(String s) {
        String[] parts = s.trim().split(" ");
        return parts[parts.length - 1].replaceAll("[^A-Za-z0-9_]", "");
    }

    // ================================================================== events

    /** Every incoming chat line (formatting stripped). */
    static void onChat(String text, String me) {
        if (isRunEnd(text)) runOver = true;
        trackLeader(text, me);
        resolvePending(text, me);
        if (!MacroModClient.settings().partyCommands) return;
        PartyMessage dm = parseDirectMessage(text);
        if (dm != null) {
            if (isInviteRequest(dm.message())) handleDmInvite(dm.sender(), me);
            return;
        }
        PartyMessage pm = parsePartyChat(text);
        if (pm == null) return;
        Spec spec = match(pm.message());
        if (spec == null) return;
        handle(pm.sender(), spec, me, pm.message());
    }

    /** Last line of the score Hypixel shows at the end of a run, won or lost. */
    static boolean isRunEnd(String text) {
        return text.trim().equals("> EXTRA STATS <");
    }

    static void onWorldChanged() {
        runOver = false;
    }

    /** Someone messaged you "!inv": invite them (creates a party if you have none). */
    private static void handleDmInvite(String sender, String me) {
        MacroSettings.Settings s = MacroModClient.settings();
        if (!s.partyDmInvite || sender.equalsIgnoreCase(me) || !MC_NAME.matcher(sender).matches()) return;
        if (isIgnored(s, sender)) {
            print(Component.translatable("macro_mod.pc.ignored_sender", sender).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (!mayLead(me)) return; // in someone else's party: we can't invite
        long now = System.currentTimeMillis();
        Long last = lastDmInvite.get(sender.toLowerCase(Locale.ROOT));
        if (last != null && now - last < DM_INVITE_COOLDOWN_MS) return;
        lastDmInvite.put(sender.toLowerCase(Locale.ROOT), now);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) run(mc, "p invite " + sender, sender);
    }

    static void trackLeader(String text, String me) {
        Matcher m;
        if ((m = JOINED_THEIRS.matcher(text)).matches()) {
            setLeader(plainName(m.group(1)), true);
        } else if ((m = LEADER_LINE.matcher(text)).matches()) {
            setLeader(plainName(m.group(1)), true);
        } else if ((m = TRANSFERRED.matcher(text)).find()) {
            setLeader(plainName(m.group(1)), true);
        } else if (PARTY_GONE.matcher(text).matches()) {
            resetLeader();
        } else if (leader == null && !knownNotLeader
                && (SOMEONE_JOINED.matcher(text).matches() || FINDER_JOINED.matcher(text).find())) {
            // Someone joined a party we have no information about. That message also goes to every
            // member, so this is only a guess that it's ours: fine for harmless commands, never
            // enough for the ones that need a confirmed leader.
            setLeader(me, false);
        } else if (NOT_LEADER.matcher(text).matches()) {
            if (me.equalsIgnoreCase(String.valueOf(leader))) leader = null;
            leaderConfirmed = false;
            knownNotLeader = true;
        }
    }

    private static void setLeader(String name, boolean confirmed) {
        leader = name;
        leaderConfirmed = confirmed;
        knownNotLeader = false;
    }

    private static void resetLeader() {
        leader = null;
        leaderConfirmed = false;
        knownNotLeader = false;
    }

    static boolean leaderConfirmed() {
        return leaderConfirmed;
    }

    // ================================================================== verifying leadership

    enum Verdict { RUN, VERIFY, IGNORE }

    /** What a dungeon command does: only a confirmed leader runs it; unknown means ask /p list. */
    static Verdict dungeonVerdict(boolean confirmed, boolean amLeader) {
        if (!confirmed) return Verdict.VERIFY;
        return amLeader ? Verdict.RUN : Verdict.IGNORE;
    }

    static boolean isListLine(String text) {
        return LIST_LINE.matcher(text).matches();
    }

    /** True for the lines of the /p list reply we asked for (they are hidden from chat). */
    static boolean shouldHide(String text) {
        return System.currentTimeMillis() < hideUntil && (text.isBlank() || isListLine(text));
    }

    private static void startVerification(String sender, Spec spec, String message) {
        long now = System.currentTimeMillis();
        if (pending != null && now < pending.deadline()) return; // already checking
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        pending = new Pending(sender, spec, message, now + VERIFY_TIMEOUT_MS);
        hideUntil = pending.deadline();
        print(Component.translatable("macro_mod.pc.verifying", sender).withStyle(ChatFormatting.GRAY));
        mc.player.connection.sendCommand("p list");
    }

    private static void finishPending() {
        pending = null;
        hideUntil = System.currentTimeMillis() + 500; // the rest of the list arrives right after the leader line
    }

    /** Called for every chat line: the /p list answer (or any leader message) settles a waiting command. */
    private static void resolvePending(String text, String me) {
        Pending p = pending;
        if (p == null) return;
        if (NOT_IN_PARTY.matcher(text).matches()) {
            finishPending();
            print(Component.translatable("macro_mod.pc.no_party", p.sender()).withStyle(ChatFormatting.GRAY));
        } else if (leaderConfirmed) {
            finishPending();
            handle(p.sender(), p.spec(), me, p.message()); // now sees a confirmed leader: runs or is refused
        }
    }

    static boolean amLeader(String me) {
        return leader != null && leader.equalsIgnoreCase(me);
    }

    /** Leader-only commands also run while unknown (Hypixel just refuses if we're not leader). */
    private static boolean mayLead(String me) {
        if (leader != null) return amLeader(me);
        return !knownNotLeader;
    }

    private static void handle(String sender, Spec spec, String me, String message) {
        MacroSettings.Settings s = MacroModClient.settings();
        // Your own messages don't warp, transfer or invite.
        if (sender.equalsIgnoreCase(me) && !selfTriggerable(spec.action())) return;
        if (isIgnored(s, sender)) {
            print(Component.translatable("macro_mod.pc.ignored_sender", sender).withStyle(ChatFormatting.GRAY));
            return;
        }
        if (spec.action() == Action.TRANSFER && !s.partyTransfer) return;
        if (spec.action() == Action.DUNGEON) {
            if (!s.partyDungeon) return;
            // Not in the middle of a run; once it is over the next one is started from inside.
            if (HypixelLocation.inDungeon() && !runOver) {
                print(Component.translatable("macro_mod.pc.in_run", sender).withStyle(ChatFormatting.GRAY));
                return;
            }
            // Strict: only a leader we have explicit proof of runs this; otherwise ask /p list first.
            switch (dungeonVerdict(leaderConfirmed, amLeader(me))) {
                case VERIFY -> {
                    startVerification(sender, spec, message);
                    return;
                }
                case IGNORE -> {
                    print(Component.translatable("macro_mod.pc.not_leader", sender).withStyle(ChatFormatting.GRAY));
                    return;
                }
                case RUN -> { }
            }
        } else if (spec.leaderOnly() && !mayLead(me)) return;
        long now = System.currentTimeMillis();
        if (now - lastRun[spec.action().ordinal()] < spec.cooldownMs()) return;
        lastRun[spec.action().ordinal()] = now;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        switch (spec.action()) {
            case TRANSFER -> run(mc, "p transfer " + sender, sender);
            case WARP -> run(mc, "p warp", sender);
            case ALLINVITE -> run(mc, "p settings allinvite", sender);
            case DUNGEON -> run(mc, "joininstance " + spec.data(), sender);
            case INVITE -> {
                // "!invite <name>" from a party member; the name is validated, never raw text.
                String target = argument(message);
                if (target != null && !target.equalsIgnoreCase(me)) run(mc, "p invite " + target, sender);
            }
            case PING -> PingMeter.measureForParty(sender); // answers a moment later, after the replies arrive
            case TPS -> {
                double tps = tps();
                if (tps >= 0) run(mc, String.format(Locale.ROOT, "pc TPS: %.1f", tps), sender);
                else print(Component.translatable("macro_mod.pc.tps_unknown").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static void run(Minecraft mc, String command, String sender) {
        print(Component.translatable("macro_mod.pc.running", "/" + command, sender).withStyle(ChatFormatting.GRAY));
        mc.player.connection.sendCommand(command);
    }

    // ================================================================== TPS

    /** Called every client tick. */
    static void tick(Minecraft mc) {
        if (mc.level == null) {
            tpsSamples.clear();
            resetLeader();
            pending = null;
            return;
        }
        long now = System.currentTimeMillis();
        if (pending != null && now >= pending.deadline()) {
            Pending p = pending;
            pending = null;
            print(Component.translatable("macro_mod.pc.verify_timeout", p.sender()).withStyle(ChatFormatting.GRAY));
        }
        if (now - lastSampleAt < 1_000) return;
        lastSampleAt = now;
        tpsSamples.addLast(new long[]{now, mc.level.getGameTime()});
        while (tpsSamples.size() > 11) tpsSamples.removeFirst();
    }

    /** Server ticks per second over the sample window; -1 until there are ~3 s of samples. */
    static double tps() {
        if (tpsSamples.size() < 4) return -1;
        long[] first = tpsSamples.peekFirst(), last = tpsSamples.peekLast();
        double seconds = (last[0] - first[0]) / 1000.0;
        if (seconds <= 0) return -1;
        return Math.min(20.0, (last[1] - first[1]) / seconds);
    }

    // ================================================================== ignore list

    static boolean isIgnored(MacroSettings.Settings s, String name) {
        return Arrays.stream(s.partyIgnored.split("[\\s,]+")).anyMatch(n -> !n.isEmpty() && n.equalsIgnoreCase(name));
    }

    /** Adds or removes a player; returns the feedback line. */
    static Component toggleIgnore(String name) {
        MacroSettings.Settings s = MacroModClient.settings();
        List<String> names = new ArrayList<>(Arrays.stream(s.partyIgnored.split("[\\s,]+")).filter(n -> !n.isEmpty()).toList());
        boolean removed = names.removeIf(n -> n.equalsIgnoreCase(name));
        if (!removed) names.add(name);
        s.partyIgnored = String.join(" ", names);
        MacroSettings.save(s);
        return Component.translatable(removed ? "macro_mod.pc.unignored" : "macro_mod.pc.ignored", name);
    }

    static Component status(String me) {
        String l = leader != null ? leader : (knownNotLeader ? "?" : "-");
        String ignored = MacroModClient.settings().partyIgnored.isBlank() ? "-" : MacroModClient.settings().partyIgnored;
        return Component.translatable("macro_mod.pc.status",
                MacroModClient.onOff(MacroModClient.settings().partyCommands), l,
                MacroModClient.onOff(amLeader(me)), ignored);
    }

    private static void print(Component msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.sendSystemMessage(Component.literal("[Party] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(msg));
    }
}
