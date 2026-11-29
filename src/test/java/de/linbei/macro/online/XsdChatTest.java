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
    void clientTagFitsTheRelayLimit() {
        assertEquals("linbeimod 0.3.2", XsdChat.clientTag("0.3.2+mc26.1"));
        assertEquals("linbeimod 0.3.2", XsdChat.clientTag("0.3.2"));
        assertEquals("linbeimod dev", XsdChat.clientTag(""));
        assertEquals("linbeimod 1.2.3", XsdChat.clientTag("1.2.3\r\n"));
        String longTag = XsdChat.clientTag("10.20.30-beta.1234+mc26.3");
        assertTrue(longTag.length() <= XsdChat.MAX_TAG_LENGTH, longTag);
        assertTrue(longTag.startsWith("linbeimod "));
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
