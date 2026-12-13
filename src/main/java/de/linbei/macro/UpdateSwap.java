package de.linbei.macro;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * Replaces the running mod jar with a downloaded one. A jar can't be deleted or replaced while
 * the game has it open (Windows locks it), so a small script is started that waits for the game
 * process to exit and then swaps the files: new jar into place first, then the old one removed.
 * No Minecraft classes here, so it can be exercised on its own.
 */
final class UpdateSwap {
    private UpdateSwap() {}

    static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
    }

    private static String scriptName(boolean windows) {
        return windows ? "apply.ps1" : "apply.sh";
    }

    /** The command that runs the script. Every path is its own argument, never pasted into code. */
    static List<String> command(boolean windows, Path script, Path oldJar, Path part, Path newJar, long gamePid) {
        if (windows) {
            String root = System.getenv("SystemRoot");
            String powershell = root != null && Files.isRegularFile(Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe"))
                    ? Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString() : "powershell.exe";
            return List.of(powershell, "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-ExecutionPolicy", "Bypass",
                    "-File", script.toString(), "-Old", oldJar.toString(), "-Part", part.toString(),
                    "-New", newJar.toString(), "-GamePid", Long.toString(gamePid));
        }
        return List.of("/bin/sh", script.toString(), oldJar.toString(), part.toString(), newJar.toString(), Long.toString(gamePid));
    }

    /** Copies the script out of the jar next to the config (overwriting an old copy). */
    static Path writeScript(boolean windows, Path dir) throws IOException {
        Files.createDirectories(dir);
        Path target = dir.resolve(scriptName(windows));
        try (InputStream in = UpdateSwap.class.getResourceAsStream("/assets/client_utilities/update/" + scriptName(windows))) {
            if (in == null) throw new IOException("update script missing from the jar");
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        return target;
    }

    /** Starts the script, detached from this process, and returns immediately. */
    static Process start(boolean windows, Path scriptDir, Path oldJar, Path part, Path newJar, long gamePid) throws IOException {
        Path script = writeScript(windows, scriptDir);
        ProcessBuilder pb = new ProcessBuilder(command(windows, script, oldJar, part, newJar, gamePid));
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        return pb.start();
    }
}
