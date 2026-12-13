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

    // ---- who said what, and when a checksum counts as confirmed

    private static UpdateChecker.Seen seen(String url, String version, String sha, String... notes) {
        return new UpdateChecker.Seen(UpdateChecker.operator(url),
                new UpdateChecker.Release(version, "page", "https://github.com/x/y/releases/download/v" + version + "/j.jar", sha,
                        java.util.List.of(notes), false));
    }

    @Test
    void operatorsAreGrouped() {
        assertEquals("github", UpdateChecker.operator("https://raw.githubusercontent.com/a/b/update-info/latest.json"));
        assertEquals("github", UpdateChecker.operator("https://api.github.com/repos/a/b/releases/latest"));
        assertEquals("jsdelivr", UpdateChecker.operator("https://fastly.jsdelivr.net/gh/a/b@update-info/latest.json"));
        assertEquals("jsdelivr", UpdateChecker.operator("https://gcore.jsdelivr.net/gh/a/b@update-info/latest.json"));
        assertEquals("ghfast.top", UpdateChecker.operator("https://ghfast.top/https://raw.githubusercontent.com/a/b/c.json"));
    }

    @Test
    void aChecksumNeedsTwoDifferentOperators() {
        // GitHub's raw file and GitHub's API are one operator: not a confirmation.
        UpdateChecker.Release onlyGithub = UpdateChecker.combine(java.util.List.of(
                seen("https://raw.githubusercontent.com/a/b/c", "0.4.0", "aa"),
                seen("https://api.github.com/a", "0.4.0", "aa")));
        assertFalse(onlyGithub.sha256Confirmed());

        UpdateChecker.Release two = UpdateChecker.combine(java.util.List.of(
                seen("https://raw.githubusercontent.com/a/b/c", "0.4.0", "AA"),
                seen("https://cdn.jsdelivr.net/gh/a/b", "0.4.0", "aa")));
        assertTrue(two.sha256Confirmed());
        assertEquals("aa", two.sha256());
    }

    @Test
    void aSingleLyingProxyCannotConfirmItsOwnFile() {
        // One proxy offers a fake checksum; the others agree on the real one.
        UpdateChecker.Release r = UpdateChecker.combine(java.util.List.of(
                seen("https://ghfast.top/https://raw.githubusercontent.com/a/b/c", "0.4.0", "fake"),
                seen("https://raw.githubusercontent.com/a/b/c", "0.4.0", "real"),
                seen("https://fastly.jsdelivr.net/gh/a/b", "0.4.0", "real")));
        assertTrue(r.sha256Confirmed());
        assertEquals("real", r.sha256());

        // Two checksums each vouched for by two operators: trust neither.
        UpdateChecker.Release conflict = UpdateChecker.combine(java.util.List.of(
                seen("https://raw.githubusercontent.com/a/b/c", "0.4.0", "one"),
                seen("https://fastly.jsdelivr.net/gh/a/b", "0.4.0", "one"),
                seen("https://ghfast.top/https://x", "0.4.0", "two"),
                seen("https://gh-proxy.com/https://x", "0.4.0", "two")));
        assertFalse(conflict.sha256Confirmed());
    }

    @Test
    void staleAnswersDoNotConfirmANewerVersion() {
        // jsDelivr still serves 0.3.9 (cached); GitHub says 0.4.0. Only the 0.4.0 answers count.
        UpdateChecker.Release r = UpdateChecker.combine(java.util.List.of(
                seen("https://fastly.jsdelivr.net/gh/a/b", "0.3.9", "old"),
                seen("https://raw.githubusercontent.com/a/b/c", "0.4.0", "new", "Fixed things")));
        assertEquals("0.4.0", r.version());
        assertFalse(r.sha256Confirmed());
        assertEquals(java.util.List.of("Fixed things"), r.notes());
        assertNull(UpdateChecker.combine(java.util.List.of()));
    }

    // ---- what's new

    @Test
    void releaseNotesAreCleanedUp() {
        assertEquals("feat: 队伍指令", UpdateChecker.cleanNote("feat: 队伍指令 by @linbeize in https://github.com/linbeize/minecraft-macro-mod/pull/5"));
        assertEquals("矿洞事件只在地牢外显示", UpdateChecker.cleanNote("矿洞事件只在地牢外显示（#30）"));
        assertEquals("two spaces", UpdateChecker.cleanNote("  two   spaces (#7) "));
        assertEquals("", UpdateChecker.cleanNote("chore: 版本号 0.3.12"));
        assertTrue(UpdateChecker.cleanNote("x".repeat(300)).length() <= 100);

        String body = """
                ## What's Changed
                * feat: A by @linbeize in https://github.com/x/y/pull/1
                * chore: 版本号 0.3.12 by @linbeize in https://github.com/x/y/pull/2
                - plain bullet (#3)
                Some prose that is not a bullet.

                **Full Changelog**: https://github.com/x/y/compare/v1...v2
                """;
        assertEquals(java.util.List.of("feat: A", "plain bullet"), UpdateChecker.notesFromMarkdown(body));
    }

    @Test
    void noteListIsCapped() {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 30; i++) body.append("- note ").append(i).append('\n');
        assertEquals(8, UpdateChecker.notesFromMarkdown(body.toString()).size());
    }

    @Test
    void updateInfoCarriesNotesAndApiCarriesTheDigest() {
        String info = """
                {"version":"0.4.0","notes":["A (#1)","B"],"assets":{"26.3":{"name":"client-utilities-0.4.0+mc26.3.jar","sha256":"abc"}}}
                """;
        assertEquals(java.util.List.of("A", "B"), UpdateChecker.parseInfo(info, "+mc26.3").notes());

        String api = """
                {"tag_name":"v0.4.0","html_url":"u","body":"- hello (#2)",
                 "assets":[{"name":"client-utilities-0.4.0+mc26.3.jar","browser_download_url":"https://x/j.jar","digest":"sha256:ABCDEF"}]}
                """;
        UpdateChecker.Release r = UpdateChecker.parse(api, "+mc26.3");
        assertEquals("ABCDEF", r.sha256());
        assertEquals(java.util.List.of("hello"), r.notes());
    }
}
