package de.linbei.macro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class UpdateInstallerTest {
    @Test
    void onlyPlainModJarNamesAreAccepted() {
        assertEquals("client-utilities-0.3.12+mc26.3.jar", UpdateInstaller.safeJarName("client-utilities-0.3.12+mc26.3.jar"));
        assertEquals("linbei-mod-0.4.0+mc26.3.jar", UpdateInstaller.safeJarName("linbei-mod-0.4.0+mc26.3.jar"));
        assertNull(UpdateInstaller.safeJarName("linbei-mod-1.jar.exe"));
        assertNull(UpdateInstaller.safeJarName("other-mod-0.4.0+mc26.3.jar"));
        assertNull(UpdateInstaller.safeJarName("../client-utilities-0.3.12+mc26.3.jar"));
        assertNull(UpdateInstaller.safeJarName("..\\evil.jar"));
        assertNull(UpdateInstaller.safeJarName("mods/client-utilities-1.jar"));
        assertNull(UpdateInstaller.safeJarName("evil.jar"));
        assertNull(UpdateInstaller.safeJarName("client-utilities-1.jar.exe"));
        assertNull(UpdateInstaller.safeJarName("client-utilities-1 .jar"));
        assertNull(UpdateInstaller.safeJarName(null));
    }

    @Test
    void sha256IsHex() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                UpdateInstaller.sha256Hex("abc".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }

    @Test
    void fileNameComesFromTheUrl() {
        assertEquals("client-utilities-0.3.12+mc26.3.jar",
                UpdateInstaller.fileNameOf("https://github.com/a/b/releases/download/v0.3.12/client-utilities-0.3.12+mc26.3.jar"));
    }

    @Test
    void everyPathIsItsOwnArgument() {
        Path script = Path.of("cfg", "apply.ps1");
        Path old = Path.of("my mods", "old one.jar");
        List<String> win = UpdateSwap.command(true, script, old, Path.of("p.part"), Path.of("n.jar"), 4242);
        assertTrue(win.contains(old.toString()), "a path with spaces stays one argument");
        assertEquals("4242", win.get(win.size() - 1));
        assertTrue(win.indexOf("-File") < win.indexOf(script.toString()));
        List<String> unix = UpdateSwap.command(false, Path.of("apply.sh"), old, Path.of("p.part"), Path.of("n.jar"), 7);
        assertEquals(List.of("/bin/sh", "apply.sh", old.toString(), "p.part", "n.jar", "7"), unix);
    }

    @Test
    void scriptsAreShippedInsideTheJar(@TempDir Path dir) throws Exception {
        assertTrue(Files.readString(UpdateSwap.writeScript(true, dir)).contains("Wait-Process"));
        assertTrue(Files.readString(UpdateSwap.writeScript(false, dir)).contains("kill -0"));
    }

    /** The real thing: the swap script waits for the "game" process to exit, then swaps the jars. */
    @Test
    void jarIsSwappedOnlyAfterTheGameHasExited(@TempDir Path dir) throws Exception {
        boolean win = UpdateSwap.isWindows();
        Path old = dir.resolve("my mods").resolve("client-utilities-0.3.11+mc26.3.jar");
        Path neu = dir.resolve("my mods").resolve("client-utilities-0.3.12+mc26.3.jar");
        Path part = dir.resolve("my mods").resolve(neu.getFileName() + ".part");
        Files.createDirectories(old.getParent());
        Files.writeString(old, "OLD");
        Files.writeString(part, "NEW");

        Process game = win
                ? new ProcessBuilder("powershell.exe", "-NoProfile", "-Command", "Start-Sleep 3").start()
                : new ProcessBuilder("sleep", "3").start();
        Process helper = UpdateSwap.start(win, dir.resolve("cfg"), old, part, neu, game.pid());

        Thread.sleep(1200);
        assertTrue(game.isAlive(), "test setup: the stand-in game should still be running");
        assertTrue(Files.exists(old) && Files.exists(part) && !Files.exists(neu), "nothing may change while the game runs");

        assertTrue(helper.waitFor(60, TimeUnit.SECONDS), "helper should finish after the game exits");
        assertEquals(0, helper.exitValue());
        assertFalse(Files.exists(old), "old jar removed");
        assertFalse(Files.exists(part), ".part renamed");
        assertEquals("NEW", Files.readString(neu));
    }
}
