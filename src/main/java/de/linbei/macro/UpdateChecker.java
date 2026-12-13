package de.linbei.macro;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Checks for a newer release once per game start (in the background) and tells the player in chat
 * the first time they are in a world. /mmacro update checks on demand.
 *
 * <p>github.com and api.github.com are slow or blocked in some regions, so the same small file
 * ({@code latest.json}, written by the release workflow to the {@code update-info} branch) is
 * requested from several places at once: GitHub directly, GitHub through public proxies, and the
 * jsDelivr CDN, plus the GitHub API. The newest answer wins, and a slow or dead source never
 * blocks the others. The chat message shows what changed and offers download links, including
 * proxied ones, and (when the file's SHA-256 is confirmed by two independent sources) an
 * "auto update" button handled by {@link UpdateInstaller}.
 */
public final class UpdateChecker {
    private static final String REPO = "linbeize/minecraft-macro-mod";
    private static final String API_LATEST = "https://api.github.com/repos/" + REPO + "/releases/latest";
    private static final String RAW_INFO = "https://raw.githubusercontent.com/" + REPO + "/update-info/latest.json";
    private static final String[] JSDELIVR_HOSTS = {"cdn", "fastly", "gcore", "testingcf"};
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";
    /** Default proxies (prefix + full GitHub URL); overridable with "updateMirrors" in settings.properties. */
    public static final String DEFAULT_MIRRORS = "https://ghfast.top/ https://gh-proxy.com/";

    private static final long PER_REQUEST_SECONDS = 6;
    private static final long OVERALL_SECONDS = 8;
    private static final int MAX_NOTES = 8;
    private static final int MAX_NOTE_CHARS = 100;

    /**
     * Result of a check. {@code jarUrl} is the GitHub URL of the jar for this Minecraft version;
     * {@code sha256} may be null; {@code sha256Confirmed} means at least two independent sources
     * gave the same checksum (required for auto update).
     */
    public record Release(String version, String pageUrl, String jarUrl, String sha256, List<String> notes, boolean sha256Confirmed) {
        Release(String version, String pageUrl, String jarUrl, String sha256) {
            this(version, pageUrl, jarUrl, sha256, List.of(), false);
        }
    }

    /** One answer and who gave it ("github", "jsdelivr", or a proxy's host). */
    record Seen(String operator, Release release) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static volatile Release latest;
    private static volatile boolean checked;
    private static volatile boolean failed;
    private static volatile boolean inFlight;
    private static boolean notified;
    /** A manual /mmacro update is waiting for its answer. */
    private static volatile boolean reportNext;

    private UpdateChecker() {}

    /** The newest release found by the last check (null if none yet / failed). */
    public static Release latest() {
        return latest;
    }

    /** "0.3.6+mc26.3" -> "0.3.6". */
    public static String currentVersion() {
        String v = FabricLoader.getInstance().getModContainer(MacroModClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0");
        int plus = v.indexOf('+');
        return plus >= 0 ? v.substring(0, plus) : v;
    }

    /** "+mc26.3" suffix of this build (which jar to download), or "" if unknown. */
    private static String mcSuffix() {
        String v = FabricLoader.getInstance().getModContainer(MacroModClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("");
        int plus = v.indexOf('+');
        return plus >= 0 ? v.substring(plus) : "";
    }

    /** Called once at startup. */
    public static void init() {
        if (MacroModClient.settings().updateCheck) checkAsync();
    }

    /** /mmacro update: check now and always report the result. */
    public static void checkNow() {
        // Report the fresh answer, not the result of an earlier check.
        if (!inFlight) checked = false;
        reportNext = true;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) print(mc, Component.translatable("macro_mod.update.checking").withStyle(ChatFormatting.GRAY));
        checkAsync();
    }

    // ================================================================== sources

    /** Proxy prefixes from the settings: https only, each ending with "/", at most 4. */
    static List<String> mirrors(String setting) {
        List<String> out = new ArrayList<>();
        if (setting == null) return out;
        for (String m : setting.trim().split("\\s+")) {
            if (!m.startsWith("https://") || m.length() < 10) continue;
            String prefix = m.endsWith("/") ? m : m + "/";
            if (!out.contains(prefix) && out.size() < 4) out.add(prefix);
        }
        return out;
    }

    /** Every place to ask: {url, kind} with kind "info" (latest.json) or "api" (GitHub API shape). */
    static List<String[]> sources(List<String> mirrors) {
        List<String[]> out = new ArrayList<>();
        out.add(new String[]{RAW_INFO, "info"});
        for (String m : mirrors) out.add(new String[]{m + RAW_INFO, "info"});
        for (String host : JSDELIVR_HOSTS) {
            out.add(new String[]{"https://" + host + ".jsdelivr.net/gh/" + REPO + "@update-info/latest.json", "info"});
        }
        out.add(new String[]{API_LATEST, "api"});
        // Some proxies forward the API too (others answer 403 and are simply ignored).
        for (String m : mirrors) out.add(new String[]{m + API_LATEST, "api"});
        return out;
    }

    /**
     * Who is behind a URL. GitHub's raw and API hosts are one operator, all jsDelivr hosts are
     * one operator, every proxy is its own. Two answers only count as independent confirmation
     * if they come from different operators.
     */
    static String operator(String url) {
        // For "https://proxy/https://raw..." the operator is the proxy, i.e. the first host.
        String host = URI.create(url).getHost();
        if (host == null) return "?";
        host = host.toLowerCase(Locale.ROOT);
        if (host.equals("raw.githubusercontent.com") || host.equals("api.github.com") || host.equals("github.com")) return "github";
        if (host.endsWith(".jsdelivr.net")) return "jsdelivr";
        return host;
    }

    private static void checkAsync() {
        if (inFlight) return;
        inFlight = true;
        String suffix = mcSuffix();
        List<String[]> sources = sources(mirrors(MacroModClient.settings().updateMirrors));

        AtomicInteger remaining = new AtomicInteger(sources.size());
        List<Seen> seen = new CopyOnWriteArrayList<>();
        AtomicBoolean done = new AtomicBoolean();
        Runnable finish = () -> {
            if (!done.compareAndSet(false, true)) return;
            Release r = combine(new ArrayList<>(seen));
            latest = r;
            failed = r == null;
            checked = true;
            inFlight = false;
        };
        // Don't wait forever for a dead source.
        CompletableFuture.runAsync(finish, CompletableFuture.delayedExecutor(OVERALL_SECONDS, TimeUnit.SECONDS));

        for (String[] source : sources) {
            HttpRequest req = HttpRequest.newBuilder(URI.create(source[0]))
                    .timeout(Duration.ofSeconds(PER_REQUEST_SECONDS))
                    .header("Accept", "application/json")
                    .header("User-Agent", "client-utilities-mod")
                    .GET()
                    .build();
            HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((resp, err) -> {
                try {
                    if (err == null && resp.statusCode() == 200) {
                        Release r = source[1].equals("api") ? parse(resp.body(), suffix) : parseInfo(resp.body(), suffix);
                        seen.add(new Seen(operator(source[0]), r));
                    } else if (err != null) {
                        MacroModClient.LOGGER.debug("Update source {} failed: {}", source[0], err.toString());
                    }
                } catch (Exception e) {
                    // A proxy that answers with an HTML page etc.: just not usable.
                    MacroModClient.LOGGER.debug("Update source {} unusable: {}", source[0], e.toString());
                } finally {
                    if (remaining.decrementAndGet() == 0) finish.run();
                }
            });
        }
    }

    /** The newer of two results (either may be null); on a tie, the one with more information. */
    static Release newer(Release a, Release b) {
        if (a == null) return b;
        if (b == null) return a;
        int c = compare(a.version(), b.version());
        if (c != 0) return c > 0 ? a : b;
        return (a.sha256() != null || b.sha256() == null) ? a : b;
    }

    /**
     * Merges all answers: the newest version, its notes and jar URL, and a checksum that is only
     * marked confirmed when two different operators gave the same one (a single compromised
     * proxy can't both fake a file and vouch for it).
     */
    static Release combine(List<Seen> seen) {
        Release best = null;
        for (Seen s : seen) best = newer(best, s.release());
        if (best == null) return null;

        Map<String, Set<String>> operatorsBySha = new HashMap<>();
        String jar = null;
        List<String> notes = List.of();
        String page = best.pageUrl();
        for (Seen s : seen) {
            Release r = s.release();
            if (compare(r.version(), best.version()) != 0) continue;
            if (r.jarUrl() != null && jar == null) jar = r.jarUrl();
            if (!r.notes().isEmpty() && notes.isEmpty()) notes = r.notes();
            if (r.sha256() != null) {
                operatorsBySha.computeIfAbsent(r.sha256().toLowerCase(Locale.ROOT), k -> new HashSet<>()).add(s.operator());
            }
        }
        String confirmed = null;
        for (Map.Entry<String, Set<String>> e : operatorsBySha.entrySet()) {
            if (e.getValue().size() >= 2) {
                if (confirmed != null) { confirmed = null; break; } // two different "confirmed" checksums: trust neither
                confirmed = e.getKey();
            }
        }
        String sha = confirmed != null ? confirmed : operatorsBySha.keySet().stream().findFirst().orElse(null);
        return new Release(best.version(), page, jar, sha, notes, confirmed != null);
    }

    // ================================================================== parsing

    /** GitHub API "releases/latest" response. */
    static Release parse(String body, String mcSuffix) {
        JsonObject o = JsonParser.parseString(body).getAsJsonObject();
        String tag = o.get("tag_name").getAsString();
        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        String page = o.has("html_url") ? o.get("html_url").getAsString() : RELEASES_PAGE;
        String jar = null, sha = null;
        if (o.has("assets") && !mcSuffix.isEmpty()) {
            for (JsonElement a : o.getAsJsonArray("assets")) {
                JsonObject asset = a.getAsJsonObject();
                String name = asset.get("name").getAsString();
                if (name.endsWith(mcSuffix + ".jar")) {
                    jar = asset.get("browser_download_url").getAsString();
                    // GitHub states a digest for release assets: "sha256:<hex>".
                    if (asset.has("digest") && !asset.get("digest").isJsonNull()) {
                        String d = asset.get("digest").getAsString();
                        if (d.startsWith("sha256:")) sha = d.substring(7);
                    }
                }
            }
        }
        String notes = o.has("body") && !o.get("body").isJsonNull() ? o.get("body").getAsString() : "";
        return new Release(version, page, jar, sha, notesFromMarkdown(notes), false);
    }

    /**
     * latest.json written by the release workflow:
     * {"version":"0.3.12","tag":"v0.3.12","page":"...","notes":["..."],
     *  "assets":{"26.3":{"name":"...jar","sha256":"..."}}}
     */
    static Release parseInfo(String body, String mcSuffix) {
        JsonObject o = JsonParser.parseString(body).getAsJsonObject();
        String version = o.get("version").getAsString();
        String tag = o.has("tag") ? o.get("tag").getAsString() : "v" + version;
        String page = o.has("page") ? o.get("page").getAsString() : RELEASES_PAGE;
        String jar = null, sha = null;
        String mc = mcSuffix.startsWith("+mc") ? mcSuffix.substring(3) : mcSuffix;
        if (o.has("assets") && !mc.isEmpty() && o.getAsJsonObject("assets").has(mc)) {
            JsonObject asset = o.getAsJsonObject("assets").getAsJsonObject(mc);
            jar = "https://github.com/" + REPO + "/releases/download/" + tag + "/" + asset.get("name").getAsString();
            if (asset.has("sha256")) sha = asset.get("sha256").getAsString();
        }
        List<String> notes = new ArrayList<>();
        if (o.has("notes") && o.get("notes").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("notes");
            for (JsonElement e : arr) {
                String n = cleanNote(e.getAsString());
                if (!n.isEmpty() && notes.size() < MAX_NOTES) notes.add(n);
            }
        }
        return new Release(version, page, jar, sha, notes, false);
    }

    /** Bullet lines ("- x" / "* x") of a release body, without "by @user in URL" and "(#12)" tails. */
    static List<String> notesFromMarkdown(String body) {
        List<String> out = new ArrayList<>();
        for (String line : body.split("\\R")) {
            String t = line.trim();
            if (!(t.startsWith("- ") || t.startsWith("* "))) continue;
            String n = cleanNote(t.substring(2));
            if (!n.isEmpty() && out.size() < MAX_NOTES) out.add(n);
        }
        return out;
    }

    static String cleanNote(String s) {
        String n = s.trim()
                .replaceAll("\\s+by @\\S+ in https?://\\S+$", "")      // generated notes: "title by @user in URL"
                .replaceAll("\\s*[(（]#\\d+[)）]\\s*$", "")             // "(#32)" tails
                .replaceAll("\\s+", " ")
                .trim();
        // Don't show the bump PR itself as a feature.
        if (n.startsWith("chore: 版本号")) return "";
        if (n.length() > MAX_NOTE_CHARS) n = n.substring(0, MAX_NOTE_CHARS - 1) + "…";
        return n;
    }

    /**
     * Compares dotted versions numerically ("0.3.10" > "0.3.9"); non-numeric parts count as 0.
     * Returns a positive number if a is newer than b.
     */
    static int compare(String a, String b) {
        String[] x = a.split("[.\\-]");
        String[] y = b.split("[.\\-]");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int c = Integer.compare(num(x, i), num(y, i));
            if (c != 0) return c;
        }
        return 0;
    }

    private static int num(String[] parts, int i) {
        if (i >= parts.length) return 0;
        try {
            return Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // ================================================================== chat

    /** Called every client tick: shows the result in chat once a player is in a world. */
    public static void tick(Minecraft mc) {
        if (!checked || mc.player == null) return;
        Release r = latest;
        boolean newer = r != null && compare(r.version(), currentVersion()) > 0;

        if (reportNext) {
            reportNext = false;
            if (failed || r == null) {
                print(mc, Component.translatable("macro_mod.update.failed").withStyle(ChatFormatting.RED));
            } else if (!newer) {
                print(mc, Component.translatable("macro_mod.update.latest", currentVersion()).withStyle(ChatFormatting.GREEN));
            } else {
                announce(mc, r);
            }
            notified = true;
            return;
        }
        if (!notified && newer && MacroModClient.settings().updateCheck) {
            notified = true;
            announce(mc, r);
        }
    }

    private static void announce(Minecraft mc, Release r) {
        MutableComponent line = Component.translatable("macro_mod.update.available", r.version(), currentVersion())
                .withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(" "))
                .append(link("macro_mod.update.open_page", r.pageUrl(), null));
        if (r.jarUrl() != null) {
            line.append(Component.literal(" ")).append(link("macro_mod.update.download", r.jarUrl(), null));
            int n = 1;
            for (String mirror : mirrors(MacroModClient.settings().updateMirrors)) {
                String extra = Component.translatable("macro_mod.update.mirror_note").getString()
                        + (r.sha256() != null ? "\nSHA-256: " + r.sha256() : "");
                line.append(Component.literal(" ")).append(
                        link(Component.translatable("macro_mod.update.mirror", n++), mirror + r.jarUrl(), extra));
            }
            if (r.sha256Confirmed() && UpdateInstaller.canInstall()) {
                line.append(Component.literal(" ")).append(Component.literal("[").append(Component.translatable("macro_mod.update.auto")).append("]")
                        .withStyle(Style.EMPTY.withColor(ChatFormatting.GREEN).withBold(true).withUnderlined(true)
                                .withClickEvent(new ClickEvent.RunCommand("/mmacro update install"))
                                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("macro_mod.update.auto.hover")))));
            }
        }
        print(mc, line);

        if (!r.notes().isEmpty()) {
            mc.player.sendSystemMessage(Component.translatable("macro_mod.update.notes").withStyle(ChatFormatting.GOLD));
            for (String note : r.notes()) {
                mc.player.sendSystemMessage(Component.literal("  • " + note).withStyle(ChatFormatting.WHITE));
            }
        }
        if (r.jarUrl() != null && !r.sha256Confirmed() && UpdateInstaller.canInstall()) {
            mc.player.sendSystemMessage(Component.translatable("macro_mod.update.auto_unavailable").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component link(String key, String url, String extraHover) {
        return link(Component.translatable(key), url, extraHover);
    }

    private static Component link(Component label, String url, String extraHover) {
        return Component.literal("[").append(label).append("]")
                .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(extraHover == null ? url : url + "\n" + extraHover))));
    }

    static void print(Minecraft mc, Component msg) {
        mc.player.sendSystemMessage(Component.literal("[Client Utilities] ").withStyle(ChatFormatting.GOLD).append(msg));
    }
}
