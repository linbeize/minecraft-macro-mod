package de.linbei.macro.feature;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChatRulesTest {
    @Test
    void autopet() {
        assertEquals("[Lvl 100] Tiger", ChatRules.autopet("Autopet equipped your [Lvl 100] Tiger! VIEW RULE"));
        assertNull(ChatRules.autopet("Party > Bob: Autopet equipped your [Lvl 100] Tiger! VIEW RULE"));
    }

    @Test
    void lifeSavers() {
        assertEquals(ChatRules.LifeSaver.BONZO, ChatRules.lifeSaver("Your Bonzo's Mask saved your life!"));
        assertEquals(ChatRules.LifeSaver.BONZO, ChatRules.lifeSaver("Your ⚚ Bonzo's Mask saved your life!"));
        assertEquals(ChatRules.LifeSaver.SPIRIT, ChatRules.lifeSaver("Second Wind Activated! Your Spirit Mask saved your life!"));
        assertEquals(ChatRules.LifeSaver.PHOENIX, ChatRules.lifeSaver("Your Phoenix Pet saved you from certain death!"));
        assertNull(ChatRules.lifeSaver("Bob: Your Bonzo's Mask saved your life!"));
        // As in a real log: a private-use icon before the name.
        assertEquals(ChatRules.LifeSaver.BONZO, ChatRules.lifeSaver("Your \uE068 Bonzo's Mask saved your life!"));
        assertEquals(ChatRules.LifeSaver.SPIRIT, ChatRules.lifeSaver("Second Wind Activated! Your \uE068 Spirit Mask saved your life!"));
        assertNull(ChatRules.lifeSaver("Party > Bob: Second Wind Activated! Your Spirit Mask saved your life!"));
    }

    @Test
    void onlyThoseOnCooldownCountAsUsed() {
        // Spirit ready again at 30 s, Bonzo at 400 s, Phoenix at 110 s.
        List<Long> readyAt = List.of(30_000L, 400_000L, 110_000L);
        assertEquals(3, LifeSavers.onCooldown(readyAt, 29_999));
        assertEquals(2, LifeSavers.onCooldown(readyAt, 30_000));
        assertEquals(1, LifeSavers.onCooldown(readyAt, 200_000));
    }

    @Test
    void usedMessage() {
        assertEquals("Bonzo Mask used (1/3)", ChatRules.usedMessage(ChatRules.LifeSaver.BONZO, 1));
        assertEquals("Phoenix Pet used (3/3)", ChatRules.usedMessage(ChatRules.LifeSaver.PHOENIX, 3));
    }

    @Test
    void rngDropSplitsAtTheLastFor() {
        assertEquals(new ChatRules.RngDrop("Recipe for Disaster", "Catacombs Floor VII"),
                ChatRules.rngDrop("RNG METER! Reselected the Recipe for Disaster for Catacombs Floor VII!"));
        assertNull(ChatRules.rngDrop("RNG METER! +100"));
    }

    @Test
    void lobby() {
        assertEquals("m12A", ChatRules.lobby("Sending to server mini12A..."));
        assertEquals("M5B", ChatRules.lobby("Sending to server mega5B..."));
        assertNull(ChatRules.lobby("Bob: Sending to server mini12A..."));
    }

    @Test
    void loreNumbers() {
        List<String> lore = List.of("Gear Score: 700", "Strength: +1,150 (+30)", "Cooldown: 180s");
        assertEquals(1150, ChatRules.strength(lore));
        assertEquals(180, ChatRules.cooldown(lore, 360));
        assertEquals(360, ChatRules.cooldown(List.of(), 360));
        assertEquals(12, ChatRules.pickaxeCooldown("Your Pickaxe ability is on cooldown for 12s."));
    }

    @Test
    void callNames() {
        assertEquals("Slayer", ChatRules.callName("Maddox the Slayer"));
        assertEquals("Elizabeth", ChatRules.callName("Elizabeth"));
        assertEquals("StJerry", ChatRules.callName("St. Jerry"));
        assertEquals("Fear", ChatRules.callName("Fear Mongerer"));
    }

    @Test
    void durations() {
        assertEquals("1s", ChatRules.duration(1));
        assertEquals("45s", ChatRules.duration(45_000));
        assertEquals("2m 5s", ChatRules.duration(125_000));
        assertEquals("1h 3m", ChatRules.duration(63 * 60_000));
        assertEquals("0s", ChatRules.duration(-5));
    }

    @Test
    void serverTps() {
        ServerTps t = new ServerTps();
        assertEquals(-1, t.tps());
        t.arrived(1_000);
        t.arrived(1_050); // double packet after a join
        t.arrived(2_000);
        assertEquals(20, t.tps(), 0.01);
        t.arrived(4_000);
        t.arrived(6_000);
        t.arrived(8_000);
        assertEquals(10, t.tps(), 0.01); // only the last few count
        assertEquals(0, t.silence(9_000));
        assertEquals(3_000, t.silence(11_000));
    }

    @Test
    void tpsFromCountedTicks() {
        ServerTps t = new ServerTps();
        assertEquals(-1, t.tickTps(0));
        for (int ms = 0; ms <= 1_000; ms += 50) t.ticked(ms);
        assertEquals(-1, t.tickTps(1_000)); // too short to tell
        for (int ms = 1_050; ms <= 20_000; ms += 50) t.ticked(ms);
        assertEquals(20, t.tickTps(20_010), 0.01);
        for (int ms = 20_100; ms <= 40_000; ms += 100) t.ticked(ms);
        assertEquals(10, t.tickTps(40_010), 0.01);
        assertEquals(5, t.tickTps(45_000), 0.2); // nothing for five seconds
        assertEquals(-1, t.tickTps(60_000));
    }

    @Test
    void ipAddressesGetTheirIpAsName() throws Exception {
        InetSocketAddress plain = new InetSocketAddress(InetAddress.getByAddress(new byte[]{(byte) 203, 0, 113, 7}), 25565);
        InetSocketAddress named = FastIpPing.named(plain);
        assertEquals("203.0.113.7", named.getAddress().getHostName());
        assertEquals(plain, named);
        // A real name is kept.
        assertNull(FastIpPing.named(new InetSocketAddress(InetAddress.getByAddress("mc.example.org", new byte[]{1, 2, 3, 4}), 25565)));
    }
}
