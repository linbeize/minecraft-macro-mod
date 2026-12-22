package de.linbei.macro.feature;

import com.mojang.authlib.properties.Property;
import de.linbei.macro.gui.Draw;
import de.linbei.macro.online.Online;
import de.linbei.macro.online.XsdChat;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Hypixel notices and small helpers. The set of features follows Ghostify by layou233
 * (https://github.com/layou233/Ghostify); its licence does not allow reuse, so this is an own
 * implementation written from the behaviour and contains none of its code or assets.
 */
public final class Features {
    private static final long TIP_EVERY_MS = 10 * 60_000, TIP_FIRST_MS = 15_000;
    private static final long TPS_AFTER_JOIN_MS = 8_000;
    private static final double LOW_TPS = 16;
    private static final int MAX_LOBBIES = 64;
    private static final String GOON_TEXTURE = "49e4e43b3e2b95785085f422f4ea875bffbce7071b1a777947f3c883d6f0155f";
    /** Pitch of the ladder sound that announces the special foraging hit. */
    private static final float FORAGING_PITCH = 0.2857143f;

    private static final Map<String, Long> lobbies = new LinkedHashMap<>();
    private static ClientLevel lastLevel;
    private static long joinedAt;
    private static long nextTipAt;
    private static boolean wasOnHypixel;
    private static long lastCasting;

    private Features() {}

    public static void init(KeyMapping.Category category) {
        Keys.register(category);
        NoticeHud.register();
        ActiveList.register();
        SpeedDial.init();
        Notices.addSource(LifeSavers::notice);
        Notices.addSource(Features::tpsNotice);
        Notices.addSource(Pickobulus::notice);
        Notices.addSource(now -> GhostPickaxe.active()
                ? new Notices.Notice(Notices.Level.COMMON, Component.translatable(Feature.GHOST_PICKAXE.titleKey()), null, -1) : null);

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = XsdChat.clean(message.getString());
            if (overlay) onActionBar(text);
            else onChat(Minecraft.getInstance(), text);
            return true;
        });
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                level.isClientSide() && entity instanceof Player target && isGoon(target) ? InteractionResult.FAIL : InteractionResult.PASS);
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) ->
                ScreenKeyboardEvents.beforeKeyPress(screen).register(TooltipScroll::onKey));
    }

    /** Features that need to know the SkyBlock area (read from the tab list, nothing is sent). */
    public static boolean needArea() {
        return Feature.GHOST_PICKAXE.on() || Feature.ZERO_PING_BREAKER.on() || Feature.GOON_BLOCKER.on();
    }

    // ================================================================== tick

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.level != lastLevel) {
            lastLevel = mc.level;
            joinedAt = now;
            ServerTps.INSTANCE.reset();
            Pickobulus.onWorldChanged();
            if (mc.level == null) {
                Notices.clear();
                LifeSavers.reset();
            }
        }
        while (Keys.dayViewer.consumeClick()) flip(Feature.DAY_VIEWER);
        while (Keys.pickobulus.consumeClick()) flip(Feature.PICKOBULUS);
        ToggleUse.tick(mc);
        GhostPickaxe.tick(mc, Keys.ghostPickaxe);
        Pickobulus.tick(mc);
        SpeedDial.tick(mc);
        LifeSavers.tick(now);
        tickAutoTip(mc, now);
    }

    private static void flip(Feature f) {
        f.set(!f.raw());
        Notices.post("flip", Notices.Level.COMMON, 1_500, Component.translatable(f.titleKey()),
                Component.translatable(f.raw() ? "options.on" : "options.off"));
    }

    private static void tickAutoTip(Minecraft mc, long now) {
        boolean hypixel = mc.player != null && Online.onHypixel();
        if (hypixel && !wasOnHypixel) nextTipAt = Math.max(nextTipAt, now + TIP_FIRST_MS);
        wasOnHypixel = hypixel;
        if (!hypixel || !Feature.AUTO_TIP.on() || now < nextTipAt) return;
        nextTipAt = now + TIP_EVERY_MS;
        mc.player.connection.sendCommand("tipall");
    }

    /** Tip again soon (after the switch was turned on, or on request). */
    public static void resetAutoTip() {
        nextTipAt = System.currentTimeMillis() + 3_000;
    }

    // ================================================================== chat

    private static void onChat(Minecraft mc, String text) {
        String entry = ChatRules.dungeonEntry(text);
        if (entry != null) {
            if (Feature.DUNGEON_ENTRY.on() && !mc.isWindowActive()) DesktopNotifier.show("Linbei Mod", entry);
            return;
        }
        String line = text.trim();
        Pickobulus.onChat(line);

        String pet = ChatRules.autopet(line);
        if (pet != null && Feature.AUTOPET.on()) {
            Notices.post("autopet", Notices.Level.WARNING, 5_000, Component.translatable("macro_mod.notice.autopet"), Component.literal(pet));
        }
        if (Feature.SPIRIT_PET.on() && ChatRules.spiritPet(line)) {
            Notices.post("spirit_pet", Notices.Level.EMERGENCY, 5_000, Component.translatable("macro_mod.notice.spirit_pet"),
                    Component.translatable("macro_mod.notice.spirit_pet.detail"));
        }
        ChatRules.LifeSaver saver = ChatRules.lifeSaver(line);
        if (saver != null) LifeSavers.trigger(mc, saver);

        ChatRules.RngDrop drop = ChatRules.rngDrop(line);
        if (drop != null && Feature.RNG_DROP.on()) {
            Notices.post("rng", Notices.Level.WARNING, 10_000, Component.literal(drop.item()).withStyle(ChatFormatting.BOLD),
                    Component.translatable("macro_mod.notice.rng.detail", drop.source()));
            if (Feature.RNG_SOUND.on()) RngSound.play();
        }
        String lobby = ChatRules.lobby(line);
        if (lobby != null) onLobby(lobby, System.currentTimeMillis());
    }

    private static void onLobby(String lobby, long now) {
        Long before = lobbies.remove(lobby);
        lobbies.put(lobby, now);
        while (lobbies.size() > MAX_LOBBIES) lobbies.remove(lobbies.keySet().iterator().next());
        if (before != null && Feature.LOBBY_HISTORY.on()) {
            Notices.post("lobby", Notices.Level.WARNING, 3_000, Component.translatable("macro_mod.notice.lobby", lobby),
                    Component.translatable("macro_mod.notice.lobby.detail", ChatRules.duration(now - before)));
        }
    }

    private static void onActionBar(String text) {
        if (!Feature.RAGNAROCK.on() || !text.trim().endsWith("CASTING")) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        ItemStack held = mc.player.getMainHandItem();
        if (!held.is(Items.GOLDEN_SWORD) || !"RAGNAROCK_AXE".equals(SkyblockItems.id(held))) return;
        long now = System.currentTimeMillis();
        boolean sameCast = now - lastCasting < 2_000; // the action bar is repeated
        lastCasting = now;
        if (sameCast) return;
        double strength = ChatRules.strength(SkyblockItems.lore(held)) * 1.5;
        Notices.post("ragnarock", Notices.Level.WARNING, 10_000, Component.translatable("macro_mod.notice.ragnarock"),
                Component.literal(String.format(Locale.ROOT, "+%.0f ❁", strength)));
    }

    // ================================================================== packets

    /** Hypixel sends one ping packet per server tick. */
    public static void onPingPacket() {
        LifeSavers.onServerTick();
    }

    public static void onSound(ClientboundSoundPacket p) {
        if (!Feature.FORAGING.on() || Math.abs(p.getPitch() - FORAGING_PITCH) > 1e-4) return;
        if (!p.getSound().value().location().equals(SoundEvents.LADDER_BREAK.location())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.distanceToSqr(p.getX(), p.getY(), p.getZ()) > 81) return;
        if (!mc.player.getMainHandItem().is(ItemTags.AXES)) return;
        boolean galatea = mc.level.getBiome(BlockPos.containing(mc.player.position())).unwrapKey()
                .map(k -> k.identifier().toString().equals("hypixel:moonglade")).orElse(false);
        if (galatea) {
            Notices.post("foraging", Notices.Level.WARNING, 1_000, Component.translatable("macro_mod.notice.foraging"), null);
        }
    }

    private static Notices.Notice tpsNotice(long now) {
        Minecraft mc = Minecraft.getInstance();
        if (!Feature.SERVER_TPS.on() || mc.level == null || mc.hasSingleplayerServer()) return null;
        long silence = ServerTps.INSTANCE.silence(ServerTps.now());
        if (silence > 0) {
            return new Notices.Notice(Notices.Level.WARNING, Component.translatable("macro_mod.notice.no_response"),
                    Component.literal(String.format(Locale.ROOT, "%.1fs", silence / 1000f)), -1);
        }
        double tps = ServerTps.INSTANCE.tps();
        boolean low = tps >= 0 && tps < LOW_TPS;
        if (tps < 0 || !low && now - joinedAt > TPS_AFTER_JOIN_MS) return null;
        return new Notices.Notice(low ? Notices.Level.WARNING : Notices.Level.BACKGROUND,
                Component.translatable("macro_mod.notice.tps", String.format(Locale.ROOT, "%.1f", tps)), null, -1);
    }

    /** For /linbei tps. */
    public static Component tpsText() {
        double tps = ServerTps.INSTANCE.tps();
        return tps < 0 ? Component.translatable("macro_mod.pc.tps_unknown")
                : Component.translatable("macro_mod.notice.tps", String.format(Locale.ROOT, "%.1f", tps));
    }

    // ================================================================== goon blocker

    private static boolean isGoon(Player target) {
        if (!Feature.GOON_BLOCKER.on() || !"Hub".equals(Online.area())) return false;
        var profile = target.getGameProfile();
        // Hypixel NPCs have random names of ten characters.
        return profile.name().length() == 10
                && profile.properties().get("textures").stream().map(Property::value).anyMatch(Features::isGoonSkin);
    }

    private static boolean isGoonSkin(String base64) {
        try {
            return new String(Base64.getDecoder().decode(base64), StandardCharsets.UTF_8).contains(GOON_TEXTURE);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ================================================================== active list

    static void addRows(Minecraft mc, List<ActiveList.Row> rows) {
        long now = System.currentTimeMillis();
        if (Feature.DAY_VIEWER.on() && mc.level != null) {
            rows.add(new ActiveList.Row(Component.translatable("macro_mod.list.day"),
                    Component.literal(String.valueOf(mc.level.getOverworldClockTime() / 24000)), Draw.ACCENT));
        }
        if (Feature.AUTO_TIP.on() && Online.onHypixel()) {
            rows.add(new ActiveList.Row(Component.translatable(Feature.AUTO_TIP.titleKey()),
                    Component.literal(ChatRules.duration(nextTipAt - now)), Draw.ACCENT));
        }
        if (ToggleUse.forced()) {
            boolean down = mc.options.keyUse.isDown();
            rows.add(new ActiveList.Row(Component.translatable(Feature.FORCE_TOGGLE_USE.titleKey()),
                    Component.literal(down ? "ON" : "OFF"), down ? Draw.GOOD : Draw.DIM));
        }
        if (GhostPickaxe.active()) {
            rows.add(new ActiveList.Row(Component.translatable(Feature.GHOST_PICKAXE.titleKey()), Component.literal("ON"), Draw.GOOD));
        }
        Pickobulus.addRow(rows, now);
        LifeSavers.addRows(rows, now);
    }
}
