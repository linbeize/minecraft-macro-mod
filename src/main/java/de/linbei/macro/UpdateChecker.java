package de.linbei.macro;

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
import java.util.List;
import java.util.concurrent.CompletableFuture;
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
 * blocks the others. The chat message offers the proxied download links next to GitHub's.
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

    /** Result of a check. {@code jarUrl} is the GitHub URL; {@code sha256} may be null. */
    public record Release(String version, String pageUrl, String jarUrl, String sha256) {}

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

    /** Every place to ask: {url, isApi}. */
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

    private static void checkAsync() {
        if (inFlight) return;
        inFlight = true;
        String suffix = mcSuffix();
        List<String[]> sources = sources(mirrors(MacroModClient.settings().updateMirrors));

        AtomicInteger remaining = new AtomicInteger(sources.size());
        java.util.concurrent.atomic.AtomicReference<Release> best = new java.util.concurrent.atomic.AtomicReference<>();
        AtomicBoolean done = new AtomicBoolean();
        Runnable finish = () -> {
            if (!done.compareAndSet(false, true)) return;
            Release r = best.get();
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
                        best.accumulateAndGet(r, UpdateChecker::newer);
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

    // ================================================================== parsing

    /** GitHub API "releases/latest" response. */
    static Release parse(String body, String mcSuffix) {
        JsonObject o = JsonParser.parseString(body).getAsJsonObject();
        String tag = o.get("tag_name").getAsString();
        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        String page = o.has("html_url") ? o.get("html_url").getAsString() : RELEASES_PAGE;
        String jar = null;
        if (o.has("assets") && !mcSuffix.isEmpty()) {
            for (JsonElement a : o.getAsJsonArray("assets")) {
                JsonObject asset = a.getAsJsonObject();
                String name = asset.get("name").getAsString();
                if (name.endsWith(mcSuffix + ".jar")) jar = asset.get("browser_download_url").getAsString();
            }
        }
        return new Release(version, page, jar, null);
    }

    /**
     * latest.json written by the release workflow:
     * {"version":"0.3.12","tag":"v0.3.12","page":"...","assets":{"26.3":{"name":"...jar","sha256":"..."}}}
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
        return new Release(version, page, jar, sha);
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
        }
        print(mc, line);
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

    private static void print(Minecraft mc, Component msg) {
        mc.player.sendSystemMessage(Component.literal("[Client Utilities] ").withStyle(ChatFormatting.GOLD).append(msg));
    }
}
