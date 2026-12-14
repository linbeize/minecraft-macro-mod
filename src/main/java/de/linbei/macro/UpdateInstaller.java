package de.linbei.macro;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * "Auto update": downloads the new jar, checks it against a SHA-256 that two independent sources
 * agree on, and arranges for it to replace the running jar once the game has exited (see
 * {@link UpdateSwap}). Only ever started by the player (the chat button or /mmacro update install).
 */
public final class UpdateInstaller {
    // The jar prefix is "client-utilities" today; "linbei-mod" is accepted too so the file can be
    // renamed in a later release without breaking auto update from the versions that ship this.
    private static final Pattern JAR_NAME = Pattern.compile("^(?:client-utilities|linbei-mod)-[0-9A-Za-z._+-]+\\.jar$");
    private static final Pattern PART_VERSION = Pattern.compile("^(?:client-utilities|linbei-mod)-([0-9][0-9A-Za-z.]*)\\+mc[0-9.]+\\.jar\\.part$");
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final long DOWNLOAD_SECONDS = 60;

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static volatile boolean busy;
    /** A downloaded update from an earlier session that never got swapped in (set at startup). */
    private static String leftoverPart;
    private static boolean leftoverShown;

    private UpdateInstaller() {}

    // ================================================================== helpers (tested)

    /** The file name only if it is a plain mod jar name (no path parts, nothing odd). */
    static String safeJarName(String name) {
        return name != null && JAR_NAME.matcher(name).matches() ? name : null;
    }

    static String sha256Hex(byte[] data) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** "https://github.com/.../client-utilities-0.3.12+mc26.3.jar" -> the file name. */
    static String fileNameOf(String url) {
        String path = URI.create(url).getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }

    // ================================================================== environment

    /** The jar this mod is running from; null in a dev environment or other unusual setups. */
    static Path currentJar() {
        try {
            ModContainer c = FabricLoader.getInstance().getModContainer(MacroModClient.MOD_ID).orElse(null);
            if (c == null || c.getOrigin().getKind() != ModOrigin.Kind.PATH) return null;
            List<Path> paths = c.getOrigin().getPaths();
            if (paths.size() != 1) return null;
            Path p = paths.get(0).toAbsolutePath().normalize();
            return Files.isRegularFile(p) && p.getFileName().toString().endsWith(".jar") ? p : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static boolean canInstall() {
        return currentJar() != null;
    }

    // ================================================================== install

    /** /mmacro update install (or the chat button). */
    public static void install() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UpdateChecker.Release r = UpdateChecker.latest();
        if (r == null || UpdateChecker.compare(r.version(), UpdateChecker.currentVersion()) <= 0) {
            say(mc, "macro_mod.update.install.no_update", ChatFormatting.RED);
            return;
        }
        if (r.jarUrl() == null || !r.sha256Confirmed()) {
            say(mc, "macro_mod.update.auto_unavailable", ChatFormatting.RED);
            return;
        }
        Path old = currentJar();
        if (old == null) {
            say(mc, "macro_mod.update.install.not_installable", ChatFormatting.RED);
            return;
        }
        String name = safeJarName(fileNameOf(r.jarUrl()));
        if (name == null) {
            say(mc, "macro_mod.update.install.bad_name", ChatFormatting.RED);
            return;
        }
        if (busy) {
            say(mc, "macro_mod.update.install.busy", ChatFormatting.YELLOW);
            return;
        }
        busy = true;
        UpdateChecker.print(mc, Component.translatable("macro_mod.update.install.downloading", r.version()).withStyle(ChatFormatting.GRAY));

        List<String> urls = new ArrayList<>();
        urls.add(r.jarUrl());
        for (String m : UpdateChecker.mirrors(MacroModClient.settings().updateMirrors)) urls.add(m + r.jarUrl());
        download(urls, r.sha256()).whenComplete((bytes, err) -> mc.execute(() -> {
            busy = false;
            if (mc.player == null) return;
            if (err != null) {
                MacroModClient.LOGGER.warn("Auto update failed", err);
                UpdateChecker.print(mc, Component.translatable("macro_mod.update.install.failed",
                        err.getCause() != null ? err.getCause().getMessage() : err.getMessage()).withStyle(ChatFormatting.RED));
                return;
            }
            stage(mc, old, name, bytes, r.version());
        }));
    }

    /**
     * Downloads from all urls at once and completes with the first body whose SHA-256 equals
     * {@code expectedSha}; anything else (wrong content, HTML error pages, too big) is dropped.
     */
    static CompletableFuture<byte[]> download(List<String> urls, String expectedSha) {
        CompletableFuture<byte[]> result = new CompletableFuture<>();
        AtomicInteger left = new AtomicInteger(urls.size());
        for (String url : urls) {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(DOWNLOAD_SECONDS))
                    .header("User-Agent", "client-utilities-mod")
                    .GET().build();
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofByteArray()).whenComplete((resp, err) -> {
                try {
                    if (err == null && resp.statusCode() == 200 && resp.body().length <= MAX_BYTES
                            && sha256Hex(resp.body()).equalsIgnoreCase(expectedSha)) {
                        result.complete(resp.body());
                    } else if (err == null) {
                        MacroModClient.LOGGER.info("Update download from {} rejected (HTTP {}, {} bytes, checksum mismatch or error page)",
                                url, resp.statusCode(), resp.body().length);
                    }
                } finally {
                    if (left.decrementAndGet() == 0) {
                        result.completeExceptionally(new IOException("no source delivered a file with the confirmed checksum"));
                    }
                }
            });
        }
        return result.orTimeout(DOWNLOAD_SECONDS + 5, TimeUnit.SECONDS);
    }

    /** Writes the verified jar next to the old one as ".part" and starts the swap script. */
    private static void stage(Minecraft mc, Path old, String name, byte[] bytes, String version) {
        Path newJar = old.resolveSibling(name);
        Path part = old.resolveSibling(name + ".part");
        try {
            Path tmp = old.resolveSibling(name + ".part.tmp");
            Files.write(tmp, bytes);
            Files.move(tmp, part, StandardCopyOption.REPLACE_EXISTING);
            Path scripts = FabricLoader.getInstance().getConfigDir().resolve("macro_mod").resolve("update");
            UpdateSwap.start(UpdateSwap.isWindows(), scripts, old, part, newJar, ProcessHandle.current().pid());
            UpdateChecker.print(mc, Component.translatable("macro_mod.update.install.done", version).withStyle(ChatFormatting.GREEN));
        } catch (IOException | RuntimeException e) {
            MacroModClient.LOGGER.warn("Could not stage the update", e);
            UpdateChecker.print(mc, Component.translatable("macro_mod.update.install.stage_failed", part.getFileName().toString(), name)
                    .withStyle(ChatFormatting.RED));
            mc.player.sendSystemMessage(openFolder(old.getParent()));
        }
    }

    // ================================================================== leftovers from an earlier session

    /** Startup: find a downloaded update that was never swapped in; delete stale ones. */
    public static void init() {
        Path jar = currentJar();
        if (jar == null || jar.getParent() == null) return;
        try (Stream<Path> files = Files.list(jar.getParent())) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String n = f.getFileName().toString();
                if (n.endsWith(".part.tmp")) { Files.deleteIfExists(f); continue; }
                Matcher m = PART_VERSION.matcher(n);
                if (!m.matches()) continue;
                if (UpdateChecker.compare(m.group(1), UpdateChecker.currentVersion()) > 0) leftoverPart = n;
                else Files.deleteIfExists(f); // not newer than what runs now: just clutter
            }
        } catch (IOException | RuntimeException e) {
            MacroModClient.LOGGER.debug("Could not look for leftover update files: {}", e.toString());
        }
    }

    /** Once per session, if the last auto update didn't finish (e.g. the helper was killed with the game). */
    public static void tick(Minecraft mc) {
        if (leftoverPart == null || leftoverShown || mc.player == null) return;
        leftoverShown = true;
        Path jar = currentJar();
        String finalName = leftoverPart.substring(0, leftoverPart.length() - ".part".length());
        UpdateChecker.print(mc, Component.translatable("macro_mod.update.leftover", leftoverPart, finalName).withStyle(ChatFormatting.YELLOW));
        if (jar != null) mc.player.sendSystemMessage(openFolder(jar.getParent()));
    }

    private static Component openFolder(Path dir) {
        return Component.literal("[").append(Component.translatable("macro_mod.update.open_folder")).append("]")
                .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent.OpenFile(dir.toString()))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(dir.toString()))));
    }

    private static void say(Minecraft mc, String key, ChatFormatting color) {
        UpdateChecker.print(mc, Component.translatable(key).withStyle(color));
    }
}
