package de.linbei.macro.online;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.linbei.macro.MacroModClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.network.chat.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * Client for the XSDChat relay used by the Skydiao mod (https://github.com/SuperShadiao/skydiao, MIT).
 * Plain TCP; each packet is a JSON object between {@link #HEADER} and {@link #END}:
 * {"message","packetType","sender","senderUUID","senderRankName"}.
 *
 * Everything received is untrusted: names are validated before they are used in commands and
 * formatting codes are stripped before anything is shown.
 */
public final class XsdChat {
    private static final byte[] HEADER = {0x00, (byte) 0xFF, 0x02, (byte) 0xFF, 0x00};
    private static final byte[] END = {0x01, (byte) 0xFF, 0x00, (byte) 0xFF, 0x01};
    private static final URI LINK_URL = URI.create("https://xiaoshadiao.club/xsdwk/chatlink?action=get");
    private static final String FALLBACK_ADDRESS = "xsdircchat.xiaoshadiao.club:831";
    private static final int MAX_PACKET = 1 << 20;
    private static final long HEARTBEAT_MS = 19_000;
    private static final long TIMEOUT_MS = 120_000;
    private static final Pattern MC_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    public enum State { OFF, CONNECTING, ONLINE, RETRYING }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "XSDChat-writer");
        t.setDaemon(true);
        return t;
    });

    private static volatile boolean wanted;
    private static volatile State state = State.OFF;
    private static volatile Thread worker;
    private static volatile Socket socket;
    private static volatile OutputStream out;
    private static volatile long lastHeard;

    private XsdChat() {}

    public static State state() {
        return state;
    }

    public static boolean online() {
        return state == State.ONLINE;
    }

    public static boolean isValidName(String name) {
        return name != null && MC_NAME.matcher(name).matches();
    }

    /** Removes § formatting codes so remote text can't fake system messages. */
    public static String clean(String s) {
        if (s == null) return "";
        String stripped = ChatFormatting.stripFormatting(s);
        return stripped == null ? "" : stripped.replace("§", "");
    }

    // ================================================================== lifecycle

    public static synchronized void setEnabled(boolean on) {
        wanted = on;
        if (on) {
            if (worker == null || !worker.isAlive()) {
                worker = new Thread(XsdChat::runLoop, "XSDChat");
                worker.setDaemon(true);
                worker.start();
            }
        } else {
            closeSocket();
            Thread w = worker;
            if (w != null) w.interrupt();
            state = State.OFF;
        }
    }

    private static void runLoop() {
        long backoff = 10_000;
        while (wanted) {
            long started = System.currentTimeMillis();
            try {
                state = State.CONNECTING;
                session();
            } catch (Exception e) {
                if (wanted) MacroModClient.LOGGER.info("XSDChat disconnected: {}", e.toString());
            } finally {
                closeSocket();
            }
            if (!wanted) break;
            if (System.currentTimeMillis() - started > 60_000) backoff = 10_000;
            state = State.RETRYING;
            try {
                Thread.sleep(backoff);
            } catch (InterruptedException e) {
                // woken by setEnabled(false), or a manual reconnect
            }
            backoff = Math.min(backoff * 2, 300_000);
        }
        state = State.OFF;
    }

    private static void session() throws IOException {
        String[] hostPort = resolveAddress().split(":");
        Socket s = new Socket();
        s.connect(new InetSocketAddress(hostPort[0], Integer.parseInt(hostPort[1])), 10_000);
        socket = s;
        out = s.getOutputStream();
        lastHeard = System.currentTimeMillis();

        sendJoin();
        state = State.ONLINE;
        MacroModClient.LOGGER.info("XSDChat connected to {}", hostPort[0]);

        Thread heart = new Thread(() -> {
            try {
                while (socket == s && !s.isClosed()) {
                    Thread.sleep(HEARTBEAT_MS);
                    if (System.currentTimeMillis() - lastHeard > TIMEOUT_MS) {
                        MacroModClient.LOGGER.info("XSDChat heartbeat timeout");
                        s.close();
                        return;
                    }
                    send(packet("heartbeat", null, false));
                }
            } catch (InterruptedException | IOException ignored) {
            }
        }, "XSDChat-heartbeat");
        heart.setDaemon(true);
        heart.start();
        try {
            readLoop(s.getInputStream());
        } finally {
            heart.interrupt();
        }
    }

    /** host:port from the Skydiao link service, falling back to the address it used to hand out. */
    private static String resolveAddress() {
        try {
            HttpRequest req = HttpRequest.newBuilder(LINK_URL).timeout(Duration.ofSeconds(8)).GET().build();
            HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            String url = r.body().trim().replaceFirst("^[a-z]+://", "");
            if (r.statusCode() == 200 && url.matches("[A-Za-z0-9.-]+:\\d{1,5}")) return url;
        } catch (Exception e) {
            MacroModClient.LOGGER.debug("XSDChat link lookup failed: {}", e.toString());
        }
        return FALLBACK_ADDRESS;
    }

    private static void sendJoin() {
        String msg = clientTag(modVersion());
        // Proves account ownership the standard way: the token goes only to Mojang's session
        // server, the relay then checks hasJoined(name, serverId) with the id we send it.
        try {
            User user = Minecraft.getInstance().getUser();
            UUID serverId = UUID.randomUUID();
            Minecraft.getInstance().services().sessionService()
                    .joinServer(user.getProfileId(), user.getAccessToken(), serverId.toString());
            msg += "|||" + serverId;
        } catch (Exception e) {
            MacroModClient.LOGGER.info("XSDChat: account not verified ({}), joining as offline", e.toString());
        }
        send(packet("join", msg, true));
    }

    /** The relay rejects client tags longer than this (isClientProhibited on the server). */
    static final int MAX_TAG_LENGTH = 20;

    /**
     * "linbeimod 0.3.2": drops the "+mc26.1" build suffix, which would push the tag past the
     * relay's 20-character limit, and never sends anything longer than that.
     */
    static String clientTag(String version) {
        String v = version == null ? "" : version.trim();
        int plus = v.indexOf('+');
        if (plus >= 0) v = v.substring(0, plus);
        v = v.replaceAll("[\\r\\n]", "");
        if (v.isEmpty()) v = "dev";
        String tag = "linbeimod " + v;
        return tag.length() > MAX_TAG_LENGTH ? tag.substring(0, MAX_TAG_LENGTH) : tag;
    }

    private static String modVersion() {
        return FabricLoader.getInstance().getModContainer(MacroModClient.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("dev");
    }

    private static void closeSocket() {
        Socket s = socket;
        socket = null;
        out = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    // ================================================================== reading

    private static void readLoop(InputStream in) throws IOException {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        boolean inPacket = false;
        int match = 0;
        int b;
        while ((b = in.read()) != -1) {
            byte[] delim = inPacket ? END : HEADER;
            if ((byte) b == delim[match]) {
                if (++match < delim.length) continue;
                match = 0;
                if (inPacket) {
                    dispatch(body.toString(StandardCharsets.UTF_8));
                    body.reset();
                }
                inPacket = !inPacket;
                continue;
            }
            if (match > 0) {
                // Partial delimiter turned out to be data.
                if (inPacket) body.write(delim, 0, match);
                match = (byte) b == delim[0] ? 1 : 0;
                if (match == 1) continue;
            }
            if (inPacket) {
                body.write(b);
                if (body.size() > MAX_PACKET) throw new IOException("packet too large");
            }
        }
        throw new IOException("connection closed");
    }

    private static void dispatch(String raw) {
        lastHeard = System.currentTimeMillis();
        int brace = raw.indexOf('{');
        if (brace < 0) return;
        Packet p;
        try {
            p = Packet.parse(JsonParser.parseString(raw.substring(brace)).getAsJsonObject());
        } catch (Exception e) {
            MacroModClient.LOGGER.debug("XSDChat bad packet: {}", e.toString());
            return;
        }
        if ("heartbeat".equals(p.type())) return;
        Minecraft.getInstance().execute(() -> {
            try {
                XsdChatHandler.handle(p);
            } catch (Exception e) {
                MacroModClient.LOGGER.warn("XSDChat handler failed for {}", p.type(), e);
            }
        });
    }

    // ================================================================== sending

    public record Packet(String type, String message, String sender, String senderUuid, String rank) {
        static Packet parse(JsonObject o) {
            return new Packet(str(o, "packetType"), str(o, "message"), str(o, "sender"), str(o, "senderUUID"), str(o, "senderRankName"));
        }

        private static String str(JsonObject o, String k) {
            JsonElement e = o.get(k);
            return e == null || e.isJsonNull() ? "" : e.getAsString();
        }
    }

    static JsonObject packet(String type, String message, boolean withSender) {
        JsonObject o = new JsonObject();
        o.addProperty("message", message);
        o.addProperty("packetType", type);
        if (withSender) {
            User user = Minecraft.getInstance().getUser();
            o.addProperty("sender", user.getName());
            o.addProperty("senderUUID", user.getProfileId().toString().replace("-", ""));
        } else {
            o.add("sender", null);
            o.add("senderUUID", null);
        }
        o.add("senderRankName", null);
        return o;
    }

    /** Queues a packet; returns false (and tells the player) when not connected. */
    public static boolean send(JsonObject packet) {
        OutputStream o = out;
        if (o == null) return false;
        byte[] body = packet.toString().getBytes(StandardCharsets.UTF_8);
        WRITER.execute(() -> {
            try {
                synchronized (o) {
                    o.write(HEADER);
                    o.write(body);
                    o.write(END);
                    o.flush();
                }
            } catch (IOException e) {
                closeSocket();
            }
        });
        return true;
    }

    public static boolean sendOrWarn(String type, String message) {
        if (online() && send(packet(type, message, true))) return true;
        print(Component.translatable("macro_mod.xsdc.not_connected").withStyle(ChatFormatting.RED));
        return false;
    }

    public static void print(Component msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.player.sendSystemMessage(Component.literal("[XSDChat] ").withStyle(ChatFormatting.GREEN).append(msg));
    }
}
