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
    void leaderIsOnlyConfirmedByExplicitMessages() {
        // Inferred from a join message: we may lead, but it is not proof.
        PartyCommands.trackLeader("[VIP] Alex joined the party.", ME);
        assertTrue(PartyCommands.amLeader(ME));
        assertFalse(PartyCommands.leaderConfirmed());
        // /p list says so: now it is.
        PartyCommands.trackLeader("Party Leader: [MVP++] " + ME + " ●", ME);
        assertTrue(PartyCommands.leaderConfirmed());
        PartyCommands.trackLeader("You left the party.", ME);
        assertFalse(PartyCommands.leaderConfirmed());
        PartyCommands.trackLeader("You have joined [MVP+] Steve's party!", ME);
        assertTrue(PartyCommands.leaderConfirmed());
        PartyCommands.trackLeader("You are not this party's leader!", ME);
        assertFalse(PartyCommands.leaderConfirmed());
    }

    @Test
    void dungeonVerdictTable() {
        assertEquals(PartyCommands.Verdict.VERIFY, PartyCommands.dungeonVerdict(false, true));
        assertEquals(PartyCommands.Verdict.VERIFY, PartyCommands.dungeonVerdict(false, false));
        assertEquals(PartyCommands.Verdict.RUN, PartyCommands.dungeonVerdict(true, true));
        assertEquals(PartyCommands.Verdict.IGNORE, PartyCommands.dungeonVerdict(true, false));
    }

    @Test
    void runIsOverOnlyWithTheScore() {
        assertTrue(PartyCommands.isRunEnd("                             > EXTRA STATS <"));
        assertFalse(PartyCommands.isRunEnd("Party > [MVP+] Steve: > EXTRA STATS <"));
        assertFalse(PartyCommands.isRunEnd("Starting in 1 second."));
    }

    @Test
    void bothNoPartyMessagesForgetTheLeader() {
        for (String line : new String[]{"You are not currently in a party.", "You are not in a party right now."}) {
            PartyCommands.trackLeader("Party Leader: [MVP+] Steve ●", "Steve");
            assertTrue(PartyCommands.leaderConfirmed());
            PartyCommands.trackLeader(line, "Steve");
            assertFalse(PartyCommands.leaderConfirmed(), line);
        }
    }

    @Test
    void recognisesPartyListLines() {
        assertTrue(PartyCommands.isListLine("-----------------------------------------------------"));
        assertTrue(PartyCommands.isListLine("Party Members (3)"));
        assertTrue(PartyCommands.isListLine("Party Leader: [MVP+] Steve ●"));
        assertTrue(PartyCommands.isListLine("Party Moderators: Alex ●"));
        assertFalse(PartyCommands.isListLine("Steve: Party Members (3)"));
        assertFalse(PartyCommands.isListLine("[Party] Steve: !f7"));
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
    void warpShortcutAndInvite() {
        assertEquals(PartyCommands.Action.WARP, PartyCommands.match("!w").action());
        assertEquals(PartyCommands.Action.INVITE, PartyCommands.match("!invite Steve").action());
        assertEquals(PartyCommands.Action.INVITE, PartyCommands.match("!inv").action());
        assertEquals("Steve", PartyCommands.argument("!invite Steve"));
        assertEquals("Alex_2", PartyCommands.argument("!inv   Alex_2 please"));
        assertNull(PartyCommands.argument("!invite"));
        assertNull(PartyCommands.argument("!invite Steve;p disband")); // not a valid name -> nothing runs
        assertNull(PartyCommands.argument("!invite ThisNameIsWayTooLong"));
    }

    @Test
    void recognisesPrivateInviteRequests() {
        var dm = PartyCommands.parseDirectMessage("From [MVP+] Steve: !inv");
        assertEquals("Steve", dm.sender());
        assertTrue(PartyCommands.isInviteRequest(dm.message()));
        assertTrue(PartyCommands.isInviteRequest(PartyCommands.parseDirectMessage("From Bob: .invite").message()));
        assertFalse(PartyCommands.isInviteRequest(PartyCommands.parseDirectMessage("From Bob: hey").message()));
        assertNull(PartyCommands.parseDirectMessage("To [MVP+] Steve: !inv"));   // our own outgoing DM
        assertNull(PartyCommands.parseDirectMessage("Party > Steve: !inv"));
    }

    @Test
    void ownMessagesOnlyTriggerAllinviteTpsAndPing() {
        assertTrue(PartyCommands.selfTriggerable(PartyCommands.Action.ALLINVITE));
        assertTrue(PartyCommands.selfTriggerable(PartyCommands.Action.PING));
        assertTrue(PartyCommands.selfTriggerable(PartyCommands.Action.TPS));
        assertFalse(PartyCommands.selfTriggerable(PartyCommands.Action.WARP));
        assertFalse(PartyCommands.selfTriggerable(PartyCommands.Action.TRANSFER));
        assertFalse(PartyCommands.selfTriggerable(PartyCommands.Action.INVITE));
    }

    @Test
    void pingIsAveragedAndRounded() {
        assertEquals("Ping: 43ms", PingMeter.format(java.util.List.of(40L, 44L, 45L)));
        assertEquals("Ping: 12ms", PingMeter.format(java.util.List.of(12L)));
    }

    @Test
    void dungeonFloorCommands() {
        var f7 = PartyCommands.match("!f7");
        assertEquals(PartyCommands.Action.DUNGEON, f7.action());
        assertTrue(f7.leaderOnly());
        assertEquals("CATACOMBS_FLOOR_SEVEN", f7.data());
        assertEquals("MASTER_CATACOMBS_FLOOR_SEVEN", PartyCommands.match("!M7").data());
        assertEquals("MASTER_CATACOMBS_FLOOR_THREE", PartyCommands.match(".m3 pls").data());
        assertEquals("CATACOMBS_FLOOR_ONE", PartyCommands.match("?f1").data());
        assertEquals("CATACOMBS_ENTRANCE", PartyCommands.match("!e").data());
        assertEquals("CATACOMBS_ENTRANCE", PartyCommands.match("!f0").data());
        assertEquals("CATACOMBS_ENTRANCE", PartyCommands.match("!entrance").data());
    }

    @Test
    void onlyRealFloorsAreAccepted() {
        for (String bad : new String[]{"!f8", "!m0", "!m8", "!f", "!m", "!f77", "!fm7", "!f7;p disband", "!ff", "!x7"}) {
            assertNull(PartyCommands.match(bad), bad);
        }
        // Whatever is typed after the label never reaches the command.
        assertEquals("CATACOMBS_FLOOR_SEVEN", PartyCommands.match("!f7 /p disband").data());
    }

    @Test
    void dungeonCommandsAreNeverTriggeredByYourOwnMessages() {
        assertFalse(PartyCommands.selfTriggerable(PartyCommands.Action.DUNGEON));
    }

    @Test
    void stripsRankFromNames() {
        assertEquals("Steve", PartyCommands.plainName("[MVP+] Steve"));
        assertEquals("Steve", PartyCommands.plainName("Steve"));
    }
}
