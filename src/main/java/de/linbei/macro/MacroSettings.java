package de.linbei.macro;

import com.mojang.blaze3d.platform.InputConstants;
import de.linbei.macro.compat.Compat;
import de.linbei.macro.feature.Feature;
import de.linbei.macro.feature.Num;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Mod preferences. Hotkeys are NOT stored here: they are normal key mappings, saved by vanilla
 * in options.txt and editable in Options → Controls. The old toggleKey/stopKey entries are
 * still read once, as defaults, so existing users keep their keys.
 */
public final class MacroSettings {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("macro_mod").resolve("settings.properties");

    private MacroSettings() {}

    public static Settings load() {
        Settings s = new Settings();
        if (!Files.exists(FILE)) return s;

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(FILE)) {
            p.load(in);
        } catch (IOException e) {
            MacroModClient.LOGGER.warn("Could not read {}", FILE, e);
            return s;
        }
        if (Compat.LEGACY_GLFW_KEYCODES) {
            s.legacyToggleKey = parseInt(p.getProperty("toggleKey"), s.legacyToggleKey);
            s.legacyStopKey = parseInt(p.getProperty("stopKey"), s.legacyStopKey);
        }
        s.repeat = Boolean.parseBoolean(p.getProperty("repeat", Boolean.toString(s.repeat)));
        s.stopOnContainer = Boolean.parseBoolean(p.getProperty("stopOnContainer", Boolean.toString(s.stopOnContainer)));
        s.showHud = Boolean.parseBoolean(p.getProperty("showHud", Boolean.toString(s.showHud)));
        s.lastScript = p.getProperty("lastScript", s.lastScript);
        s.imeEditor = Boolean.parseBoolean(p.getProperty("imeEditor", Boolean.toString(s.imeEditor)));
        s.chEvents = Boolean.parseBoolean(p.getProperty("chEvents", Boolean.toString(s.chEvents)));
        s.chEventsX = parseInt(p.getProperty("chEventsX"), s.chEventsX);
        s.chEventsY = parseInt(p.getProperty("chEventsY"), s.chEventsY);
        s.ircEnabled = Boolean.parseBoolean(p.getProperty("ircEnabled", Boolean.toString(s.ircEnabled)));
        s.ircJoinTip = Boolean.parseBoolean(p.getProperty("ircJoinTip", Boolean.toString(s.ircJoinTip)));
        s.ircBlocked = p.getProperty("ircBlocked", s.ircBlocked);
        s.shaftReceive = Boolean.parseBoolean(p.getProperty("shaftReceive", Boolean.toString(s.shaftReceive)));
        s.shaftBroadcast = Boolean.parseBoolean(p.getProperty("shaftBroadcast", Boolean.toString(s.shaftBroadcast)));
        s.shaftAutoInvite = Boolean.parseBoolean(p.getProperty("shaftAutoInvite", Boolean.toString(s.shaftAutoInvite)));
        s.corpseHighlight = Boolean.parseBoolean(p.getProperty("corpseHighlight", Boolean.toString(s.corpseHighlight)));
        s.chatCopy = Boolean.parseBoolean(p.getProperty("chatCopy", Boolean.toString(s.chatCopy)));
        s.infiniteChat = Boolean.parseBoolean(p.getProperty("infiniteChat", Boolean.toString(s.infiniteChat)));
        s.updateCheck = Boolean.parseBoolean(p.getProperty("updateCheck", Boolean.toString(s.updateCheck)));
        s.updateMirrors = p.getProperty("updateMirrors", s.updateMirrors);
        s.partyCommands = Boolean.parseBoolean(p.getProperty("partyCommands", Boolean.toString(s.partyCommands)));
        s.partyTransfer = Boolean.parseBoolean(p.getProperty("partyTransfer", Boolean.toString(s.partyTransfer)));
        s.partyDungeon = Boolean.parseBoolean(p.getProperty("partyDungeon", Boolean.toString(s.partyDungeon)));
        s.partyDmInvite = Boolean.parseBoolean(p.getProperty("partyDmInvite", Boolean.toString(s.partyDmInvite)));
        s.sprintHud = Boolean.parseBoolean(p.getProperty("sprintHud", Boolean.toString(s.sprintHud)));
        s.sprintStyle = (int) Math.floorMod((long) parseInt(p.getProperty("sprintStyle"), s.sprintStyle), 3L);
        s.sprintShowSprint = Boolean.parseBoolean(p.getProperty("sprintShowSprint", Boolean.toString(s.sprintShowSprint)));
        s.sprintShowSneak = Boolean.parseBoolean(p.getProperty("sprintShowSneak", Boolean.toString(s.sprintShowSneak)));
        s.sprintShowSwim = Boolean.parseBoolean(p.getProperty("sprintShowSwim", Boolean.toString(s.sprintShowSwim)));
        s.sprintAnchor = SprintHud.Anchor.parse(p.getProperty("sprintAnchor", ""), s.sprintAnchor);
        s.sprintX = parseInt(p.getProperty("sprintX"), s.sprintX);
        s.sprintY = parseInt(p.getProperty("sprintY"), s.sprintY);
        s.sprintScale = Math.max(SprintHud.MIN_SCALE, Math.min(SprintHud.MAX_SCALE, parseInt(p.getProperty("sprintScale"), s.sprintScale)));
        s.sprintDoll = Boolean.parseBoolean(p.getProperty("sprintDoll", Boolean.toString(s.sprintDoll)));
        s.sprintDollBelow = Boolean.parseBoolean(p.getProperty("sprintDollBelow", Boolean.toString(s.sprintDollBelow)));
        s.showOwnName = Boolean.parseBoolean(p.getProperty("showOwnName", Boolean.toString(s.showOwnName)));
        s.packCache = Boolean.parseBoolean(p.getProperty("packCache", Boolean.toString(s.packCache)));
        s.partyIgnored = p.getProperty("partyIgnored", s.partyIgnored);
        for (Feature f : Feature.values()) {
            String v = p.getProperty("feature." + f.id());
            if (v != null) s.features.put(f, Boolean.parseBoolean(v));
        }
        for (Num n : Num.values()) {
            s.numbers.put(n, n.clamp(parseInt(p.getProperty("number." + n.id()), n.def)));
        }
        return s;
    }

    public static void save(Settings s) {
        try {
            Files.createDirectories(FILE.getParent());
            Properties p = new Properties();
            p.setProperty("repeat", Boolean.toString(s.repeat));
            p.setProperty("stopOnContainer", Boolean.toString(s.stopOnContainer));
            p.setProperty("showHud", Boolean.toString(s.showHud));
            p.setProperty("imeEditor", Boolean.toString(s.imeEditor));
            p.setProperty("chEvents", Boolean.toString(s.chEvents));
            p.setProperty("chEventsX", Integer.toString(s.chEventsX));
            p.setProperty("chEventsY", Integer.toString(s.chEventsY));
            p.setProperty("ircEnabled", Boolean.toString(s.ircEnabled));
            p.setProperty("ircJoinTip", Boolean.toString(s.ircJoinTip));
            p.setProperty("ircBlocked", s.ircBlocked);
            p.setProperty("shaftReceive", Boolean.toString(s.shaftReceive));
            p.setProperty("shaftBroadcast", Boolean.toString(s.shaftBroadcast));
            p.setProperty("shaftAutoInvite", Boolean.toString(s.shaftAutoInvite));
            p.setProperty("corpseHighlight", Boolean.toString(s.corpseHighlight));
            p.setProperty("chatCopy", Boolean.toString(s.chatCopy));
            p.setProperty("infiniteChat", Boolean.toString(s.infiniteChat));
            p.setProperty("updateCheck", Boolean.toString(s.updateCheck));
            p.setProperty("updateMirrors", s.updateMirrors);
            p.setProperty("partyCommands", Boolean.toString(s.partyCommands));
            p.setProperty("partyTransfer", Boolean.toString(s.partyTransfer));
            p.setProperty("partyDungeon", Boolean.toString(s.partyDungeon));
            p.setProperty("partyDmInvite", Boolean.toString(s.partyDmInvite));
            p.setProperty("sprintHud", Boolean.toString(s.sprintHud));
            p.setProperty("sprintStyle", Integer.toString(s.sprintStyle));
            p.setProperty("sprintShowSprint", Boolean.toString(s.sprintShowSprint));
            p.setProperty("sprintShowSneak", Boolean.toString(s.sprintShowSneak));
            p.setProperty("sprintShowSwim", Boolean.toString(s.sprintShowSwim));
            p.setProperty("sprintAnchor", s.sprintAnchor.name());
            p.setProperty("sprintX", Integer.toString(s.sprintX));
            p.setProperty("sprintY", Integer.toString(s.sprintY));
            p.setProperty("sprintScale", Integer.toString(s.sprintScale));
            p.setProperty("sprintDoll", Boolean.toString(s.sprintDoll));
            p.setProperty("sprintDollBelow", Boolean.toString(s.sprintDollBelow));
            p.setProperty("showOwnName", Boolean.toString(s.showOwnName));
            p.setProperty("packCache", Boolean.toString(s.packCache));
            p.setProperty("partyIgnored", s.partyIgnored);
            for (Feature f : Feature.values()) p.setProperty("feature." + f.id(), Boolean.toString(s.feature(f)));
            for (Num n : Num.values()) p.setProperty("number." + n.id(), Integer.toString(s.number(n)));
            if (s.lastScript != null) p.setProperty("lastScript", s.lastScript);
            try (OutputStream out = Files.newOutputStream(FILE)) {
                p.store(out, "Macro mod settings (hotkeys live in options.txt)");
            }
        } catch (IOException e) {
            MacroModClient.LOGGER.warn("Could not write {}", FILE, e);
        }
    }

    private static int parseInt(String s, int def) {
        if (s == null) return def;
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static class Settings {
        /** Only used as the default key of the mapping; vanilla options.txt takes precedence. */
        public int legacyToggleKey = InputConstants.KEY_F8;
        public int legacyStopKey = InputConstants.KEY_F9;
        public boolean repeat = true;
        public boolean stopOnContainer = true;
        public boolean showHud = true;
        public String lastScript = "example";
        /** Vanilla text widgets with IME (Chinese input). Off by default: enabling IME crashed some clients (Lunar). */
        public boolean imeEditor = false;
        /** Mining events overlay (api.soopy.dev); off by default, it makes network requests. */
        public boolean chEvents = false;
        public int chEventsX = ChEventsHud.DEFAULT_X;
        public int chEventsY = ChEventsHud.DEFAULT_Y;
        /** XSDChat relay (Skydiao); off by default, it connects to a third-party server. */
        public boolean ircEnabled = false;
        public boolean ircJoinTip = true;
        /** Space-separated names whose XSDChat packets are ignored. */
        public String ircBlocked = "";
        public boolean shaftReceive = true;
        public boolean shaftBroadcast = false;
        public boolean shaftAutoInvite = false;
        /** Glowing outline on Mineshaft corpses and Littlefoot. */
        public boolean corpseHighlight = false;
        /** Right-click a chat line to copy the message. */
        public boolean chatCopy = true;
        /** Keep up to ChatTools.LONG_HISTORY chat messages instead of vanilla 100. */
        public boolean infiniteChat = true;
        /** Check GitHub for a newer release at startup and say so in chat. */
        public boolean updateCheck = true;
        /** GitHub proxy prefixes (space separated) used for update checks and the "accelerated download" links. */
        public String updateMirrors = UpdateChecker.DEFAULT_MIRRORS;
        /** Party chat commands (!warp, !allinv, !ping, !tps, !pt). */
        public boolean partyCommands = true;
        /** !pt / !ptme hands the party over, so it has its own switch. */
        public boolean partyTransfer = true;
        /** !f1-!f7 / !m1-!m7 in party chat -> /joininstance (a party member can send you into a dungeon). */
        public boolean partyDungeon = true;
        /** Someone private-messages you "!inv" -> /p invite them. */
        public boolean partyDmInvite = true;
        /** Sprint / sneak / swim status on the HUD (Toggle Sprint Display feature set). Off by default. */
        public boolean sprintHud = false;
        public int sprintStyle = SprintHud.STYLE_FULL;
        public boolean sprintShowSprint = true;
        public boolean sprintShowSneak = true;
        public boolean sprintShowSwim = true;
        public SprintHud.Anchor sprintAnchor = SprintHud.Anchor.TOP_LEFT;
        public int sprintX = 6;
        public int sprintY = 120;
        /** Percent. */
        public int sprintScale = 100;
        public boolean sprintDoll = false;
        public boolean sprintDollBelow = false;
        /** Your own name tag in third person and in the inventory. */
        public boolean showOwnName = true;
        /** Keep server resource packs loaded between sessions (see PackCache). */
        public boolean packCache = true;
        /** Space-separated players whose party chat commands are ignored. */
        public String partyIgnored = "";
        /** On/off features and number options; a missing entry means the default. */
        public final Map<Feature, Boolean> features = new EnumMap<>(Feature.class);
        public final Map<Num, Integer> numbers = new EnumMap<>(Num.class);

        public boolean feature(Feature f) {
            Boolean on = features.get(f);
            return on == null ? f.defaultOn : on;
        }

        public int number(Num n) {
            Integer v = numbers.get(n);
            return v == null ? n.def : v;
        }
    }
}
