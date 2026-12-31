package de.linbei.macro.feature;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.MacroSettings;

import java.util.Locale;

/**
 * Simple on/off features. Values are kept in settings.properties as {@code feature.<id>}.
 * Texts are {@code macro_mod.feature.<id>} and {@code macro_mod.feature.<id>.desc}.
 */
public enum Feature {
    // ---- notices (only read chat, sounds and packets; nothing is sent, except LIFE_SAVER_PARTY)
    AUTOPET(true),
    SPIRIT_PET(true),
    LIFE_SAVER(true),
    /** The one notice that sends something: a party message, so it is off until asked for. */
    LIFE_SAVER_PARTY(false),
    RAGNAROCK(true),
    RNG_DROP(true),
    RNG_SOUND(true, RNG_DROP),
    FORAGING(true),
    LOBBY_HISTORY(true),
    SERVER_TPS(true),
    PICKOBULUS(false),
    // ---- HUD
    ACTIVE_LIST(true),
    DAY_VIEWER(false, ACTIVE_LIST),
    HUD_TPS(false),
    HUD_PING(false),
    // ---- Hypixel helpers
    SPEED_DIAL(true),
    MAGE_BEAM(true),
    MAGE_BEAM_FADE(true, MAGE_BEAM),
    MAGE_BEAM_RAINBOW(false, MAGE_BEAM),
    MAGE_BEAM_NO_PARTICLES(true, MAGE_BEAM),
    MAGE_BEAM_NO_SHEEP(true, MAGE_BEAM),
    // ---- controls and picture
    GOON_BLOCKER(false),
    SPECTATOR_FOG(true),
    NO_SUFFOCATION(true),
    HIDE_ARMOR(false),
    HIDE_ARMOR_HEAD_ONLY(false, HIDE_ARMOR),
    HIDE_ARMOR_OTHERS(false, HIDE_ARMOR),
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

    Feature(boolean defaultOn) {
        this(defaultOn, null);
    }

    Feature(boolean defaultOn, Feature parent) {
        this.defaultOn = defaultOn;
        this.parent = parent;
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
