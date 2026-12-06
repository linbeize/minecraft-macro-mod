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

/**
 * Checks the GitHub repository for a newer release once per game start (in the background) and
 * tells the player in chat the first time they are in a world. /mmacro update checks on demand.
 */
public final class UpdateChecker {
    private static final String REPO = "linbeize/minecraft-macro-mod";
    private static final URI LATEST = URI.create("https://api.github.com/repos/" + REPO + "/releases/latest");
    public static final String RELEASES_PAGE = "https://github.com/" + REPO + "/releases";

    /** Result of the last successful check. */
    public record Release(String version, String pageUrl, String jarUrl) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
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

    private static void checkAsync() {
        if (inFlight) return;
        inFlight = true;
        HttpRequest req = HttpRequest.newBuilder(LATEST)
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "client-utilities-mod")
                .GET()
                .build();
        HTTP.sendAsync(req, HttpResponse.BodyHandlers.ofString()).whenComplete((resp, err) -> {
            try {
                if (err != null) throw err;
                if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
                latest = parse(resp.body(), mcSuffix());
                failed = false;
            } catch (Throwable t) {
                failed = true;
                MacroModClient.LOGGER.info("Update check failed: {}", t.toString());
            } finally {
                checked = true;
                inFlight = false;
            }
        });
    }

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
        return new Release(version, page, jar);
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
                .append(link("macro_mod.update.open_page", r.pageUrl()));
        if (r.jarUrl() != null) {
            line.append(Component.literal(" ")).append(link("macro_mod.update.download", r.jarUrl()));
        }
        print(mc, line);
    }

    private static Component link(String key, String url) {
        return Component.literal("[").append(Component.translatable(key)).append("]")
                .withStyle(Style.EMPTY.withColor(ChatFormatting.AQUA).withUnderlined(true)
                        .withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal(url))));
    }

    private static void print(Minecraft mc, Component msg) {
        mc.player.sendSystemMessage(Component.literal("[Client Utilities] ").withStyle(ChatFormatting.GOLD).append(msg));
    }
}
