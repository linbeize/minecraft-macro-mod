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

    private static final String INFO = """
            {"version":"0.3.12","tag":"v0.3.12","page":"https://github.com/linbeize/minecraft-macro-mod/releases/tag/v0.3.12",
             "assets":{"26.2":{"name":"client-utilities-0.3.12+mc26.2.jar","sha256":"aaa"},
                       "26.3":{"name":"client-utilities-0.3.12+mc26.3.jar","sha256":"bbb"}}}
            """;

    @Test
    void parsesTheUpdateInfoFile() {
        UpdateChecker.Release r = UpdateChecker.parseInfo(INFO, "+mc26.3");
        assertEquals("0.3.12", r.version());
        assertEquals("https://github.com/linbeize/minecraft-macro-mod/releases/tag/v0.3.12", r.pageUrl());
        assertEquals("https://github.com/linbeize/minecraft-macro-mod/releases/download/v0.3.12/client-utilities-0.3.12+mc26.3.jar", r.jarUrl());
        assertEquals("bbb", r.sha256());
        // A Minecraft version we have no jar for still tells you a new version exists.
        UpdateChecker.Release other = UpdateChecker.parseInfo(INFO, "+mc27.0");
        assertEquals("0.3.12", other.version());
        assertNull(other.jarUrl());
    }

    @Test
    void anHtmlErrorPageFromAProxyIsRejected() {
        assertThrows(RuntimeException.class, () -> UpdateChecker.parseInfo("<html>403 Forbidden</html>", "+mc26.3"));
    }

    @Test
    void theNewestSourceWinsEvenIfItAnsweredLast() {
        UpdateChecker.Release stale = new UpdateChecker.Release("0.3.10", "p", "j", null);
        UpdateChecker.Release fresh = new UpdateChecker.Release("0.3.12", "p", "j", "sha");
        assertEquals(fresh, UpdateChecker.newer(stale, fresh));
        assertEquals(fresh, UpdateChecker.newer(fresh, stale));
        assertEquals(fresh, UpdateChecker.newer(null, fresh));
        assertNull(UpdateChecker.newer(null, null));
        // Same version: keep the one that carries the checksum.
        UpdateChecker.Release noSha = new UpdateChecker.Release("0.3.12", "p", "j", null);
        assertEquals(fresh, UpdateChecker.newer(noSha, fresh));
    }

    @Test
    void mirrorListIsCleanedUp() {
        assertEquals(java.util.List.of("https://ghfast.top/", "https://gh-proxy.com/"),
                UpdateChecker.mirrors("https://ghfast.top  https://gh-proxy.com/ https://ghfast.top/"));
        assertEquals(java.util.List.of(), UpdateChecker.mirrors(""));
        assertEquals(java.util.List.of(), UpdateChecker.mirrors("http://insecure.example/ ftp://x"));
        assertEquals(4, UpdateChecker.mirrors("https://a.example/ https://b.example/ https://c.example/ https://d.example/ https://e.example/").size());
    }

    @Test
    void asksGithubTheProxiesAndTheCdnAtTheSameTime() {
        java.util.List<String[]> sources = UpdateChecker.sources(java.util.List.of("https://ghfast.top/"));
        java.util.List<String> urls = sources.stream().map(s -> s[0]).toList();
        assertTrue(urls.contains("https://raw.githubusercontent.com/linbeize/minecraft-macro-mod/update-info/latest.json"));
        assertTrue(urls.contains("https://ghfast.top/https://raw.githubusercontent.com/linbeize/minecraft-macro-mod/update-info/latest.json"));
        assertTrue(urls.stream().anyMatch(u -> u.startsWith("https://fastly.jsdelivr.net/gh/linbeize/minecraft-macro-mod@update-info/")));
        assertTrue(urls.stream().anyMatch(u -> u.startsWith("https://api.github.com/")));
        assertTrue(urls.contains("https://ghfast.top/https://api.github.com/repos/linbeize/minecraft-macro-mod/releases/latest"));
        assertTrue(urls.stream().allMatch(u -> u.startsWith("https://")));
    }
}
