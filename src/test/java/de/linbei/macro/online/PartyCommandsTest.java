package de.linbei.macro.online;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PartyCommandsTest {
    private static final String ME = "linbei";

    @BeforeEach
    void reset() {
        // No party at the start of each test.
        PartyCommands.trackLeader("You left the party.", ME);
    }

    @Test
    void parsesPartyChatWithRanksAndLevels() {
        var m = PartyCommands.parsePartyChat("Party > [MVP+] Steve: !warp");
        assertEquals("Steve", m.sender());
        assertEquals("!warp", m.message());
        assertEquals("Alex_2", PartyCommands.parsePartyChat("Party > [123] [VIP] Alex_2: !pt").sender());
        assertEquals("Bob", PartyCommands.parsePartyChat("Party > Bob: hi").sender());
        assertNull(PartyCommands.parsePartyChat("[MVP+] Steve: !warp"));      // not party chat
        assertNull(PartyCommands.parsePartyChat("Guild > Steve: !warp"));
    }

    @Test
    void matchesCommandsAndAliases() {
        assertEquals(PartyCommands.Action.WARP, PartyCommands.match("!warp").action());
        assertEquals(PartyCommands.Action.WARP, PartyCommands.match(".pw now pls").action());
        assertEquals(PartyCommands.Action.TRANSFER, PartyCommands.match("?PTME").action());
        assertEquals(PartyCommands.Action.ALLINVITE, PartyCommands.match("!allinv").action());
        assertEquals(PartyCommands.Action.TPS, PartyCommands.match("!tps").action());
        assertNull(PartyCommands.match("!warpx"));
        assertNull(PartyCommands.match("warp"));
        assertNull(PartyCommands.match("!"));
    }

    @Test
    void tracksPartyLeader() {
        PartyCommands.trackLeader("You have joined [MVP+] Steve's party!", ME);
        assertFalse(PartyCommands.amLeader(ME));
        PartyCommands.trackLeader("The party was transferred to linbei by [MVP+] Steve", ME);
        assertTrue(PartyCommands.amLeader(ME));
        PartyCommands.trackLeader("[VIP] Steve has disbanded the party!", ME);
        assertFalse(PartyCommands.amLeader(ME));

        // Someone joins while we had no party: we invited them, so we lead.
        PartyCommands.trackLeader("[VIP] Alex joined the party.", ME);
        assertTrue(PartyCommands.amLeader(ME));
        PartyCommands.trackLeader("Party Leader: [MVP++] Bob ●", ME);
        assertFalse(PartyCommands.amLeader(ME));
    }

    @Test
    void stripsRankFromNames() {
        assertEquals("Steve", PartyCommands.plainName("[MVP+] Steve"));
        assertEquals("Steve", PartyCommands.plainName("Steve"));
    }
}
