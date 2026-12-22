package de.linbei.macro;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.PackReloadConfig;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.client.resources.server.ServerPackManager.PackPromptStatus;
import net.minecraft.server.packs.DownloadQueue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Drives the real vanilla ServerPackManager; only downloading and reloading are faked. */
class PackCacheTest {
    private static final UUID A = new UUID(0, 1), B = new UUID(0, 2), C = new UUID(0, 3);
    private static final HashCode HA = sha("a"), HB = sha("b"), HC = sha("c");

    @TempDir Path dir;
    private Path file;
    private long now = 1_000;
    private final List<List<UUID>> reloads = new ArrayList<>();
    private final List<String> answers = new ArrayList<>();
    private PackCache cache;
    private ServerPackManager manager;

    private static HashCode sha(String s) {
        return Hashing.sha1().hashBytes(s.getBytes());
    }

    @BeforeEach
    void setUp() {
        file = dir.resolve("cache.txt");
        cache = new PackCache(() -> now);
        manager = newManager();
    }

    private ServerPackManager newManager() {
        return new ServerPackManager(
                (requests, done) -> {
                    DownloadQueue.BatchResult result = new DownloadQueue.BatchResult();
                    requests.forEach((id, r) -> result.downloaded().put(id, dir.resolve(id.toString())));
                    done.accept(result);
                },
                new PackLoadFeedback() {
                    @Override public void reportUpdate(UUID id, Update u) { answers.add(id.getLeastSignificantBits() + " " + u); }
                    @Override public void reportFinalResult(UUID id, FinalResult r) { answers.add(id.getLeastSignificantBits() + " " + r); }
                },
                callbacks -> {
                    reloads.add(callbacks.packsToLoad().stream().map(PackReloadConfig.IdAndPath::id).toList());
                    callbacks.onSuccess();
                },
                () -> {}, PackPromptStatus.ALLOWED);
    }

    /** What the pushPack mixin does. */
    private boolean push(UUID id, HashCode hash) throws Exception {
        if (cache.push(manager, id, hash)) return true;
        URL url = URI.create("http://localhost/pack.zip").toURL();
        manager.pushPack(id, url, hash);
        return false;
    }

    private void settle() {
        for (int i = 0; i < 4; i++) manager.tick();
    }

    private void join(String host, Object... idsAndHashes) throws Exception {
        cache.configuring();
        manager.allowServerPacks();
        for (int i = 0; i < idsAndHashes.length; i += 2) push((UUID) idsAndHashes[i], (HashCode) idsAndHashes[i + 1]);
        settle();
        cache.configured(manager, host);
        settle();
    }

    private void leave() {
        cache.disconnected(manager, file);
        manager.resetPromptStatus();
        settle();
    }

    private void joinLeave(String host, Object... packs) throws Exception {
        join(host, packs);
        leave();
        reloads.clear();
        answers.clear();
    }

    @Test
    void rejoiningTheSameServerDoesNotReload() throws Exception {
        join("s", A, HA, B, HB);
        assertEquals(List.of(List.of(A, B)), reloads);
        List<String> first = answers.stream().sorted().toList();
        leave();
        assertEquals(1, reloads.size());
        answers.clear();
        join("s", A, HA, B, HB);
        assertEquals(1, reloads.size());
        assertEquals(first, answers.stream().sorted().toList(), "the server gets the same answers as for a real load");
    }

    @Test
    void packsSentAfterJoiningAreClaimedToo() throws Exception {
        joinLeave("s", A, HA);
        join("s");
        assertTrue(reloads.isEmpty());
        assertTrue(push(A, HA));
        now += PackCache.SETTLE_MS;
        cache.tick(manager, true);
        settle();
        assertTrue(reloads.isEmpty());
    }

    @Test
    void anotherServerWithoutPacksGetsNone() throws Exception {
        joinLeave("s", A, HA);
        join("other");
        assertEquals(List.of(List.of()), reloads);
    }

    @Test
    void singleplayerGetsNone() throws Exception {
        joinLeave("s", A, HA);
        join(null);
        assertEquals(List.of(List.of()), reloads);
    }

    @Test
    void onlyRequestedPacksStay() throws Exception {
        joinLeave("s", A, HA, B, HB);
        join("s", B, HB);
        assertEquals(List.of(List.of(B)), reloads);
    }

    @Test
    void changedPackIsLoadedAgain() throws Exception {
        joinLeave("s", A, HA);
        cache.configuring();
        manager.allowServerPacks();
        assertFalse(push(A, HC));
        settle();
        assertEquals(List.of(List.of(A)), reloads);
    }

    @Test
    void packWithoutHashIsNeverKept() throws Exception {
        joinLeave("s", A, null);
        join("s");
        assertTrue(manager.packs.isEmpty());
    }

    @Test
    void differentOrderIsHonoured() throws Exception {
        joinLeave("s", A, HA, B, HB);
        join("s", B, HB, A, HA);
        assertEquals(List.of(B, A), reloads.getLast());
    }

    @Test
    void newPackBelowAnOldOneIsHonoured() throws Exception {
        joinLeave("s", A, HA);
        join("s", C, HC, A, HA);
        assertEquals(List.of(C, A), reloads.getLast());
    }

    @Test
    void clearAndResendDoesNotReload() throws Exception {
        join("s", A, HA);
        reloads.clear();
        cache.popAll(manager);
        settle();
        assertTrue(push(A, HA));
        now += PackCache.SETTLE_MS;
        cache.tick(manager, true);
        settle();
        assertTrue(reloads.isEmpty());
    }

    /** SkyBlock -> lobby (clear, nothing sent) -> SkyBlock (sent once we are in). */
    @Test
    void movingThroughALobbyDoesNotReload() throws Exception {
        join("s");
        push(A, HA);
        settle();
        now += PackCache.SETTLE_MS;
        cache.tick(manager, true);
        reloads.clear();
        for (int i = 0; i < 2; i++) {
            cache.popAll(manager);
            join("s");
            now += 60_000;
            cache.tick(manager, true);
            settle();
        }
        assertTrue(push(A, HA));
        settle();
        assertTrue(reloads.isEmpty());
    }

    @Test
    void removedByIdThenSentAgainDoesNotReload() throws Exception {
        join("s", A, HA);
        reloads.clear();
        assertTrue(cache.pop(manager, A));
        join("s");
        assertTrue(push(A, HA));
        settle();
        assertTrue(reloads.isEmpty());
        assertFalse(cache.pop(manager, C), "unknown pack: left to vanilla");
    }

    @Test
    void removedByIdThenOtherPackReplacesIt() throws Exception {
        join("s", A, HA);
        cache.pop(manager, A);
        push(C, HC);
        now += PackCache.SETTLE_MS;
        cache.tick(manager, true);
        settle();
        assertEquals(List.of(C), reloads.getLast());
    }

    @Test
    void clearWhileSwitchingDoesNotReload() throws Exception {
        join("s", A, HA);
        reloads.clear();
        cache.configuring();
        cache.popAll(manager);
        cache.configured(manager, "s");
        settle();
        assertTrue(push(A, HA));
        settle();
        assertTrue(reloads.isEmpty());
    }

    @Test
    void leavingFromALobbyStillRemembersThePacks() throws Exception {
        join("s", A, HA);
        cache.popAll(manager);
        leave();
        assertEquals(List.of(new PackCache.Entry(A, HA.toString())), PackCache.load(file).packs());
    }

    @Test
    void clearThenOtherPackReplacesTheOldOne() throws Exception {
        join("s", A, HA);
        cache.popAll(manager);
        push(C, HC);
        now += PackCache.SETTLE_MS;
        cache.tick(manager, true);
        settle();
        assertEquals(List.of(C), reloads.getLast());
    }

    @Test
    void declinedPacksAreNotConfirmed() throws Exception {
        joinLeave("s", A, HA);
        cache.configuring();
        manager.rejectServerPacks();
        assertFalse(push(A, HA));
        assertEquals(List.of("1 DECLINED"), answers);
    }

    @Test
    void switchingOffDropsKeptPacks() throws Exception {
        joinLeave("s", A, HA);
        cache.tick(manager, false);
        settle();
        assertEquals(List.of(List.of()), reloads);
    }

    @Test
    void survivesARestart() throws Exception {
        joinLeave("s", A, HA, B, HB);
        Path downloads = dir.resolve("downloads");
        for (var e : List.of(new PackCache.Entry(A, "a"), new PackCache.Entry(B, "damaged"))) {
            Path p = downloads.resolve(e.id().toString()).resolve((e.id().equals(A) ? HA : HB).toString());
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.sha1());
        }
        cache = new PackCache(() -> now);
        manager = newManager();
        assertEquals(List.of(A), cache.restoreInto(manager, downloads, file).stream().map(PackReloadConfig.IdAndPath::id).toList());
        join("s", A, HA);
        assertTrue(reloads.isEmpty());
    }

    @Test
    void ignoresBrokenCacheFiles() throws Exception {
        assertNull(PackCache.load(file));
        Files.writeString(file, "");
        assertNull(PackCache.load(file));
        Files.writeString(file, "host\nnot-a-uuid " + HA);
        assertNull(PackCache.load(file));
        Files.writeString(file, "host\n" + A + " ../../secret\n" + B + " " + HB + "\n");
        assertEquals(new PackCache.Saved("host", List.of(new PackCache.Entry(B, HB.toString()))), PackCache.load(file));
    }
}
