package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;

import java.util.Locale;

/**
 * Simple on/off features. Values are kept in settings.properties as {@code feature.<id>}.
 * Texts are {@code macro_mod.feature.<id>} and {@code macro_mod.feature.<id>.desc}.
 */
public enum Feature {
    // ---- notices (only read chat, sounds and packets; nothing is sent)
    AUTOPET(true),
    SPIRIT_PET(true),
    LIFE_SAVER(true),
    RAGNAROCK(true),
    RNG_DROP(true),
    RNG_SOUND(true, RNG_DROP),
    FORAGING(true),
    LOBBY_HISTORY(true),
    SERVER_TPS(true),
    DUNGEON_ENTRY(true),
    PICKOBULUS(false),
    // ---- HUD
    ACTIVE_LIST(true),
    DAY_VIEWER(false, ACTIVE_LIST),
    // ---- Hypixel helpers
    SPEED_DIAL(true),
    AUTO_TIP(false, null, true),
    GHOST_PICKAXE(false, null, true),
    ZERO_PING_BREAKER(false, null, true),
    // ---- controls and picture
    FORCE_TOGGLE_USE(false, null, true),
    GOON_BLOCKER(false),
    NO_SHORTBOW_PULL(true),
    SPECTATOR_FOG(true),
    NO_SUFFOCATION(true),
    NO_COMMAND_CONFIRM(false),
    GUI_BLUR(true),
    // ---- tooltips
    TOOLTIP_SCROLL(true),
    TOOLTIP_SHIFT(true, TOOLTIP_SCROLL),
    TOOLTIP_RESET(true, TOOLTIP_SCROLL),
    TOOLTIP_TOP(false, TOOLTIP_SCROLL),
    TOOLTIP_WASD(false, TOOLTIP_SCROLL),
    TOOLTIP_INVERT_X(false, TOOLTIP_SCROLL),
    TOOLTIP_INVERT_Y(false, TOOLTIP_SCROLL),
    // ---- network
    FAST_IP_PING(true);

    public final boolean defaultOn;
    /** Only does something while this one is on too. */
    public final Feature parent;
    /** Acts for the player or changes game rules: may break the rules of a server. */
    public final boolean risky;

    Feature(boolean defaultOn) {
        this(defaultOn, null, false);
    }

    Feature(boolean defaultOn, Feature parent) {
        this(defaultOn, parent, false);
    }

    Feature(boolean defaultOn, Feature parent, boolean risky) {
        this.defaultOn = defaultOn;
        this.parent = parent;
        this.risky = risky;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String titleKey() {
        return "macro_mod.feature." + id();
    }

    public String descKey() {
        return titleKey() + ".desc";
    }

    /** On, including the parent switch. Safe to call from mixins before the mod has loaded its settings. */
    public boolean on() {
        MacroSettings.Settings s = MacroModClient.settings();
        return s != null && s.feature(this) && (parent == null || parent.on());
    }

    /** The switch itself, ignoring the parent. */
    public boolean raw() {
        return MacroModClient.settings().feature(this);
    }

    public void set(boolean on) {
        MacroSettings.Settings s = MacroModClient.settings();
        s.features.put(this, on);
        MacroSettings.save(s);
    }
}
