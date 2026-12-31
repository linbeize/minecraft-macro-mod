package de.linbei.macro.feature;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** What Hypixel chat lines mean. Pure text handling, so it can be tested without the game. */
final class ChatRules {
    private static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your (.+?)!");
    private static final Pattern RNG = Pattern.compile("^RNG METER! Reselected the (.+) for (.+)!");
    private static final Pattern LOBBY = Pattern.compile("^Sending to server ([A-Za-z0-9]+)\\.\\.\\.");
    private static final Pattern PICK_COOLDOWN = Pattern.compile("^Your Pickaxe ability is on cooldown for (\\d+)s");
    private static final Pattern STRENGTH = Pattern.compile("^Strength: \\+([\\d,]+(?:\\.\\d+)?)");
    private static final Pattern COOLDOWN = Pattern.compile("^Cooldown: (\\d+)s");

    /** Hypixel puts an icon before the item name (a private-use character in recent versions). */
    private static final Pattern SAVED = Pattern.compile(
            "^(?:Second Wind Activated! )?Your \\W*(Bonzo's Mask|Spirit Mask|Phoenix Pet) saved (?:your life|you from certain death)!");

    enum LifeSaver {
        BONZO("Bonzo Mask", 360), SPIRIT("Spirit Mask", 30), PHOENIX("Phoenix Pet", 60);

        final String chatName;
        final int cooldownSeconds;

        LifeSaver(String chatName, int cooldownSeconds) {
            this.chatName = chatName;
            this.cooldownSeconds = cooldownSeconds;
        }
    }

    record RngDrop(String item, String source) {}

    private ChatRules() {}

    /** "Autopet equipped your [Lvl 100] Tiger! VIEW RULE" → "[Lvl 100] Tiger"; null if it is something else. */
    static String autopet(String line) {
        Matcher m = AUTOPET.matcher(line);
        return m.find() ? m.group(1) : null;
    }

    static boolean spiritPet(String line) {
        return line.startsWith("Your Spirit Pet hit ");
    }

    static LifeSaver lifeSaver(String line) {
        Matcher m = SAVED.matcher(line);
        if (!m.find()) return null;
        return switch (m.group(1)) {
            case "Bonzo's Mask" -> LifeSaver.BONZO;
            case "Spirit Mask" -> LifeSaver.SPIRIT;
            default -> LifeSaver.PHOENIX;
        };
    }

    /** "Bonzo Mask used (1/3)": {@code used} different ones of the three were used this run, this one included. */
    static String usedMessage(LifeSaver s, int used) {
        return s.chatName + " used (" + used + "/" + LifeSaver.values().length + ")";
    }

    static RngDrop rngDrop(String line) {
        Matcher m = RNG.matcher(line);
        return m.find() ? new RngDrop(m.group(1), m.group(2)) : null;
    }

    /** Lobby id in the short form ("mini12A" → "m12A", "mega5B" → "M5B"), or null. */
    static String lobby(String line) {
        Matcher m = LOBBY.matcher(line);
        return m.find() ? shortLobby(m.group(1)) : null;
    }

    static String shortLobby(String id) {
        if (id.startsWith("mini")) return "m" + id.substring(4);
        if (id.startsWith("mega")) return "M" + id.substring(4);
        return id;
    }

    /** Seconds from "Your Pickaxe ability is on cooldown for 12s.", or -1. */
    static int pickaxeCooldown(String line) {
        Matcher m = PICK_COOLDOWN.matcher(line);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Value of the "Strength: +150 (+30)" line, or 0. */
    static double strength(List<String> lore) {
        for (String line : lore) {
            Matcher m = STRENGTH.matcher(line.trim());
            if (m.find()) return Double.parseDouble(m.group(1).replace(",", ""));
        }
        return 0;
    }

    /** Value of the "Cooldown: 180s" line, or the fallback. */
    static int cooldown(List<String> lore, int fallback) {
        for (String line : lore) {
            Matcher m = COOLDOWN.matcher(line.trim());
            if (m.find()) return Integer.parseInt(m.group(1));
        }
        return fallback;
    }

    /** Short name for /call: normally the last word of the contact's name. */
    static String callName(String contact) {
        return switch (contact) {
            case "Fear Mongerer" -> "Fear";
            case "Jotraeline Greatforge" -> "Jotraeline";
            case "Lumber Merchant" -> "Lumber";
            case "St. Jerry" -> "StJerry";
            default -> contact.substring(contact.lastIndexOf(' ') + 1);
        };
    }

    /** "2m 5s", "45s", "1h 3m". */
    static String duration(long ms) {
        long s = Math.max(0, (ms + 999) / 1000);
        if (s < 60) return s + "s";
        if (s < 3600) return s / 60 + "m " + s % 60 + "s";
        return s / 3600 + "h " + s % 3600 / 60 + "m";
    }
}
