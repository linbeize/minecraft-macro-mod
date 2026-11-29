package de.linbei.macro.online;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MineshaftShareTest {
    @Test
    void recognisesBothPortalMessages() {
        assertTrue(MineshaftShare.isPortalMessage("MINESHAFT! A Mineshaft portal spawned nearby!"));
        assertTrue(MineshaftShare.isPortalMessage("WOW! You found a Glacite Mineshaft portal!"));
        assertFalse(MineshaftShare.isPortalMessage("[XSDChat] someone: Mineshaft portal pls"));
        assertFalse(MineshaftShare.isPortalMessage("You found a Lapis corpse"));
    }
}
