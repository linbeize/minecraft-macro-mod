package de.linbei.macro;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UpdateCheckerTest {
    @Test
    void comparesNumerically() {
        assertTrue(UpdateChecker.compare("0.3.10", "0.3.9") > 0);
        assertTrue(UpdateChecker.compare("0.4.0", "0.3.99") > 0);
        assertTrue(UpdateChecker.compare("1.0", "0.9.9") > 0);
        assertEquals(0, UpdateChecker.compare("0.3.6", "0.3.6"));
        assertEquals(0, UpdateChecker.compare("0.3", "0.3.0"));
        assertTrue(UpdateChecker.compare("0.3.5", "0.3.6") < 0);
    }

    @Test
    void parsesReleaseAndPicksJarForThisMinecraftVersion() {
        String body = """
                {"tag_name":"v0.3.7","html_url":"https://github.com/linbeize/minecraft-macro-mod/releases/tag/v0.3.7",
                 "assets":[
                  {"name":"client-utilities-0.3.7+mc26.2.jar","browser_download_url":"https://example/26.2.jar"},
                  {"name":"client-utilities-0.3.7+mc26.3.jar","browser_download_url":"https://example/26.3.jar"}]}
                """;
        UpdateChecker.Release r = UpdateChecker.parse(body, "+mc26.3");
        assertEquals("0.3.7", r.version());
        assertEquals("https://github.com/linbeize/minecraft-macro-mod/releases/tag/v0.3.7", r.pageUrl());
        assertEquals("https://example/26.3.jar", r.jarUrl());
        assertNull(UpdateChecker.parse(body, "+mc26.1").jarUrl());
    }
}
