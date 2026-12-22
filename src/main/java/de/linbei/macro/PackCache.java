package de.linbei.macro;

import com.google.common.hash.HashCode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackLoadFeedback;
import net.minecraft.client.resources.server.PackReloadConfig;
import net.minecraft.client.resources.server.ServerPackManager;
import net.minecraft.client.resources.server.ServerPackManager.ActivationStatus;
import net.minecraft.client.resources.server.ServerPackManager.PackDownloadStatus;
import net.minecraft.client.resources.server.ServerPackManager.PackPromptStatus;
import net.minecraft.client.resources.server.ServerPackManager.RemovalReason;
import net.minecraft.client.resources.server.ServerPackManager.ServerPackData;
import net.minecraft.server.packs.repository.Pack;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Keeps server resource packs loaded after you leave, so rejoining the server doesn't reload all
 * resources twice (behaviour of the ResourcePackCached mod; written from scratch).
 *
 * <p>Vanilla drops every server pack on disconnect. Here loaded packs stay ("kept") until we know
 * what the next server wants: a pack it asks for again (same id and SHA-1) is simply confirmed;
 * whatever it doesn't ask for is removed. The last server's packs are also part of the very first
 * resource load after a restart.
 */
public final class PackCache {
    /** During play, how long after the server's last pack message unclaimed packs are removed. */
    static final long SETTLE_MS = 1_500;

    /** One remembered pack; the file is downloads/&lt;id&gt;/&lt;sha1&gt;, vanilla's own download cache. */
    record Entry(UUID id, String sha1) {}

    record Saved(String host, List<Entry> packs) {}

    private static final PackCache INSTANCE = new PackCache(System::currentTimeMillis);

    private final LongSupplier clock;
    /** Loaded packs the current (or next) server hasn't asked for. */
    private final Set<UUID> kept = new HashSet<>();
    /** The server the kept packs came from. */
    private String keptHost;
    private String host;
    private boolean inPlay;
    /** The server said something about packs since we connected. */
    private boolean touched;
    /** When to remove unclaimed packs; 0 = not scheduled. */
    private long sweepAt;

    PackCache(LongSupplier clock) {
        this.clock = clock;
    }

    // ================================================================== wiring

    private static boolean enabled() {
        MacroSettings.Settings s = MacroModClient.settings();
        // The original mod does the same job with its own hooks; two of them would fight.
        return s != null && s.packCache && !FabricLoader.getInstance().isModLoaded("rpc");
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("macro_mod").resolve("pack_cache.txt");
    }

    static void init() {
        ClientConfigurationConnectionEvents.INIT.register((handler, mc) -> mc.execute(INSTANCE::configuring));
        ClientConfigurationConnectionEvents.COMPLETE.register((handler, mc) -> {
            String ip = handler.serverData == null ? null : handler.serverData.ip;
            mc.execute(() -> INSTANCE.configured(mc.getDownloadedPackSource().manager, ip));
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> INSTANCE.tick(mc.getDownloadedPackSource().manager, enabled()));
        if (!enabled()) return;
        Minecraft mc = Minecraft.getInstance();
        DownloadedPackSource source = mc == null ? null : mc.getDownloadedPackSource();
        if (source == null) {
            MacroModClient.LOGGER.warn("Server pack cache: started too early, packs load on join as usual");
            return;
        }
        try {
            INSTANCE.restore(source, mc.gameDirectory.toPath().resolve("downloads"), file());
        } catch (RuntimeException e) {
            MacroModClient.LOGGER.warn("Server pack cache: could not restore, packs load on join as usual", e);
        }
    }

    /** Mixin: vanilla is about to drop all server packs because we left. True = handled here. */
    public static boolean onDisconnect(ServerPackManager manager) {
        if (!enabled()) return false;
        INSTANCE.disconnected(manager, file());
        return true;
    }

    /** Mixin: the server asked to drop all packs. True = handled here. */
    public static boolean onPopAll(ServerPackManager manager) {
        if (!enabled()) return false;
        INSTANCE.popAll(manager);
        return true;
    }

    /** Mixin: the server asked to drop one pack. True = handled here. */
    public static boolean onPop(ServerPackManager manager, UUID id) {
        return enabled() && INSTANCE.pop(manager, id);
    }

    /** Mixin: the server sent a pack. True = it is already loaded, nothing left to do. */
    public static boolean onPush(ServerPackManager manager, UUID id, HashCode hash) {
        return enabled() && INSTANCE.push(manager, id, hash);
    }

    // ================================================================== logic (tested)

    void disconnected(ServerPackManager manager, Path file) {
        keepLoaded(manager);
        if (host != null) { // null: singleplayer, or we never got past connecting
            keptHost = host;
            save(file, new Saved(host, loaded(manager)));
        }
        host = null;
        inPlay = false;
        touched = false;
        sweepAt = 0;
    }

    /**
     * Networks clear all packs when moving you between their servers and send the same ones again,
     * sometimes much later (lobby in between). So on the same network a clear alone unloads
     * nothing, like in ResourcePackCached; packs go when others are sent instead or you leave.
     */
    void popAll(ServerPackManager manager) {
        keepLoaded(manager);
        if (host != null) keptHost = host;
        log("server cleared all packs, keeping {} loaded", kept.size());
    }

    /** The same for a single pack. False: not a loaded pack, vanilla deals with it. */
    boolean pop(ServerPackManager manager, UUID id) {
        if (manager.packs.stream().noneMatch(p -> p.id.equals(id) && isLoaded(p))) return false;
        kept.add(id);
        if (host != null) keptHost = host;
        log("server removed pack {}, keeping it loaded", id);
        return true;
    }

    boolean push(ServerPackManager manager, UUID id, HashCode hash) {
        touched = true;
        sweepAt = clock.getAsLong() + SETTLE_MS;
        if (hash == null || manager.packPromptStatus != PackPromptStatus.ALLOWED || !claimable(manager, id, hash)) {
            log("server sent pack {} (sha1 {}, {}): has to be loaded; loaded now: {}", id, hash, manager.packPromptStatus, loaded(manager));
            kept.remove(id); // vanilla replaces a pack with the same id itself
            return false;
        }
        kept.remove(id);
        log("server sent pack {}: already loaded", id);
        // The answers vanilla gives for a pack it had to load.
        PackLoadFeedback feedback = manager.packLoadFeedback;
        feedback.reportUpdate(id, PackLoadFeedback.Update.ACCEPTED);
        feedback.reportUpdate(id, PackLoadFeedback.Update.DOWNLOADED);
        feedback.reportFinalResult(id, PackLoadFeedback.FinalResult.APPLIED);
        return true;
    }

    /** Joining, or a proxy moving us to another server: packs are settled when this phase ends, not by time. */
    void configuring() {
        inPlay = false;
        touched = sweepAt != 0; // packs sent just before the move still decide what stays
    }

    /** The configuration phase is over; we are about to enter the world. */
    void configured(ServerPackManager manager, String ip) {
        host = ip;
        inPlay = true;
        // Same server and not a word about packs yet: it probably sends them once we are in.
        if (touched || ip == null || !ip.equals(keptHost)) sweep(manager);
        touched = false;
        sweepAt = 0;
    }

    void tick(ServerPackManager manager, boolean enabled) {
        if (!enabled) {
            if (!kept.isEmpty()) sweep(manager);
        } else if (inPlay && sweepAt != 0 && clock.getAsLong() >= sweepAt) {
            sweep(manager);
        }
    }

    private static void log(String message, Object... args) {
        MacroModClient.LOGGER.info("Server pack cache: " + message, args);
    }

    /** Marks loaded packs as kept and removes the rest (still downloading, or impossible to recognise again). */
    private void keepLoaded(ServerPackManager manager) {
        kept.clear();
        for (ServerPackData p : manager.packs) {
            if (p.isRemoved()) continue;
            if (isLoaded(p)) kept.add(p.id);
            else p.setRemovalReasonIfNotSet(RemovalReason.SERVER_REMOVED);
        }
        manager.registerForUpdate();
    }

    /** Packs without a hash (such as the one inside a singleplayer world) can't be matched later. */
    private static boolean isLoaded(ServerPackData p) {
        return !p.isRemoved() && p.activationStatus == ActivationStatus.ACTIVE && p.hash != null && p.path != null;
    }

    private void sweep(ServerPackManager manager) {
        if (!kept.isEmpty()) log("unloading {} (server {}, packs came from {})", kept, host, keptHost);
        for (UUID id : kept) manager.popPack(id);
        kept.clear();
        sweepAt = 0;
    }

    /**
     * Same pack, and in the right place: later packs override earlier ones, so anything above it
     * must be a leftover that is either claimed next (keeping its order) or removed.
     */
    private boolean claimable(ServerPackManager manager, UUID id, HashCode hash) {
        boolean found = false;
        for (ServerPackData p : manager.packs) {
            if (p.isRemoved()) continue;
            if (p.id.equals(id)) found = isLoaded(p) && hash.equals(p.hash);
            else if (found && !kept.contains(p.id)) return false;
        }
        return found;
    }

    private static List<Entry> loaded(ServerPackManager manager) {
        return manager.packs.stream().filter(PackCache::isLoaded).map(p -> new Entry(p.id, p.hash.toString())).toList();
    }

    // ================================================================== across restarts

    /** Before the first resource load: makes the last server's packs part of it. */
    private void restore(DownloadedPackSource source, Path downloads, Path file) {
        List<PackReloadConfig.IdAndPath> files = restoreInto(source.manager, downloads, file);
        if (files.isEmpty()) return;
        List<Pack> packs = source.loadRequestedPacks(files);
        if (packs == null) {
            forget(source.manager, file);
            return;
        }
        source.packSource = DownloadedPackSource.configureSource(packs);
        // If the game can't load with these packs, vanilla's recovery asks this what to load instead.
        source.pendingReload = new PackReloadConfig.Callbacks() {
            private boolean failed;

            @Override public void onSuccess() {}

            @Override public void onFailure(boolean recovery) {
                failed = true;
                forget(source.manager, file);
            }

            @Override public List<PackReloadConfig.IdAndPath> packsToLoad() {
                return failed ? List.of() : files;
            }
        };
        MacroModClient.LOGGER.info("Server pack cache: loading {} pack(s) of {} at startup", files.size(), keptHost);
    }

    /** Adds the remembered packs, as already loaded, if their files are still there and intact. */
    List<PackReloadConfig.IdAndPath> restoreInto(ServerPackManager manager, Path downloads, Path file) {
        Saved saved = load(file);
        if (saved == null) return List.of();
        List<PackReloadConfig.IdAndPath> files = new ArrayList<>();
        for (Entry e : saved.packs()) {
            Path path = downloads.resolve(e.id().toString()).resolve(e.sha1());
            try {
                if (!Files.isRegularFile(path) || !e.sha1().equals(sha1(path))) continue;
                ServerPackData p = new ServerPackData(e.id(), path.toUri().toURL(), HashCode.fromString(e.sha1()));
                p.path = path;
                p.promptAccepted = true;
                p.downloadStatus = PackDownloadStatus.DONE;
                p.activationStatus = ActivationStatus.ACTIVE;
                manager.packs.add(p);
                kept.add(e.id());
                files.add(new PackReloadConfig.IdAndPath(e.id(), path));
            } catch (MalformedURLException ex) {
                throw new IllegalStateException(ex);
            } catch (IOException ex) {
                MacroModClient.LOGGER.warn("Server pack cache: could not read {}: {}", path, ex.toString());
            }
        }
        keptHost = saved.host();
        return files;
    }

    private void forget(ServerPackManager manager, Path file) {
        MacroModClient.LOGGER.warn("Server pack cache: the remembered packs don't load, dropping them");
        manager.packs.removeIf(p -> kept.contains(p.id));
        kept.clear();
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            MacroModClient.LOGGER.warn("Could not delete {}", file, e);
        }
    }

    /** First line: server address; then one "id sha1" line per pack, lowest priority first. */
    static void save(Path file, Saved saved) {
        try {
            if (saved.packs().isEmpty()) {
                Files.deleteIfExists(file);
                return;
            }
            List<String> lines = new ArrayList<>();
            lines.add(saved.host());
            for (Entry e : saved.packs()) lines.add(e.id() + " " + e.sha1());
            Files.createDirectories(file.getParent());
            Files.write(file, lines);
        } catch (IOException e) {
            MacroModClient.LOGGER.warn("Could not write {}", file, e);
        }
    }

    /** Null if there is nothing usable. */
    static Saved load(Path file) {
        if (!Files.isRegularFile(file)) return null;
        try {
            List<String> lines = Files.readAllLines(file);
            List<Entry> packs = new ArrayList<>();
            for (String line : lines.subList(Math.min(1, lines.size()), lines.size())) {
                String[] parts = line.trim().split(" ");
                // The hash becomes part of a file name: accept nothing but a plain SHA-1.
                if (parts.length != 2 || !parts[1].matches("[0-9a-f]{40}")) continue;
                packs.add(new Entry(UUID.fromString(parts[0]), parts[1]));
            }
            return packs.isEmpty() ? null : new Saved(lines.get(0), packs);
        } catch (IOException | IllegalArgumentException e) {
            MacroModClient.LOGGER.warn("Could not read {}: {}", file, e.toString());
            return null;
        }
    }

    private static String sha1(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path)) {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            in.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(), md));
            return HexFormat.of().formatHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
