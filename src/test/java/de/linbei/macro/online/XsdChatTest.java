package de.linbei.macro.online;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XsdChatTest {
    @Test
    void stripsFormattingFromRemoteText() {
        assertEquals("[SYSTEM] hi", XsdChat.clean("§c[SYSTEM] §fhi"));
        assertEquals("a b", XsdChat.clean("a§ b"));
        assertEquals("", XsdChat.clean(null));
    }

    @Test
    void onlyPlainMinecraftNamesAreAccepted() {
        assertTrue(XsdChat.isValidName("Steve_123"));
        assertFalse(XsdChat.isValidName("a b"));
        assertFalse(XsdChat.isValidName("x;p disband"));
        assertFalse(XsdChat.isValidName("ThisNameIsWayTooLong"));
        assertFalse(XsdChat.isValidName(""));
    }
}
