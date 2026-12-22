package de.linbei.macro.feature;

import com.google.common.collect.ImmutableMultimap;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.gui.Draw;
import de.linbei.macro.online.Online;
import de.linbei.macro.online.XsdChat;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Abiphone speed dial: remembers the contacts seen in the Abiphone menu and calls them from a
 * small list on the HUD, using only the arrow keys. Nothing is sent until a contact is chosen.
 */
final class SpeedDial {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("macro_mod").resolve("contacts.json");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long HIDE_MS = 10_000;
    private static final int VISIBLE = 7, ROW_H = 18, WIDTH = 130;

    static final class Contact {
        /** Skin of the head in the menu (base64 texture property), may be null. */
        String skin;
        boolean starred;
        transient ResolvableProfile head;
    }

    private static final class Book {
        Map<String, Contact> contacts = new TreeMap<>();
    }

    private enum Page { CLOSED, MENU, STARRED, ALL }

    private static Book book = new Book();
    private static Page page = Page.CLOSED;
    private static int menuIndex;
    private static int index;
    private static long lastAction;

    private SpeedDial() {}

    static void init() {
        load();
        ScreenEvents.BEFORE_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof ContainerScreen cs)) return;
            String title = XsdChat.clean(cs.getTitle().getString());
            if (title.startsWith("Abiphone Basic") || title.startsWith("Abiphone X") || title.startsWith("Abiphone Flip")) {
                ScreenEvents.remove(screen).register(s -> scan(cs.getMenu().getContainer()));
            }
        });
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MacroModClient.MOD_ID, "speed_dial"),
                (g, delta) -> draw(g, Minecraft.getInstance()));
    }

    // ================================================================== contacts

    private static void load() {
        try {
            if (!Files.exists(FILE)) return;
            Book b = GSON.fromJson(Files.readString(FILE, StandardCharsets.UTF_8), Book.class);
            if (b != null && b.contacts != null) {
                b.contacts.values().removeIf(java.util.Objects::isNull);
                book = b;
            }
        } catch (IOException | RuntimeException e) {
            MacroModClient.LOGGER.warn("Could not read {}", FILE, e);
        }
    }

    private static void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(book), StandardCharsets.UTF_8);
        } catch (IOException e) {
            MacroModClient.LOGGER.warn("Could not write {}", FILE, e);
        }
    }

    /** Reads the contact heads of an open Abiphone menu (the middle 7 columns of rows 2 to 5). */
    private static void scan(Container container) {
        if (!Feature.SPEED_DIAL.on() || container.getContainerSize() < 45) return;
        Map<String, String> found = new HashMap<>();
        for (int row = 1; row <= 4; row++) {
            for (int col = 1; col <= 7; col++) {
                ItemStack stack = container.getItem(row * 9 + col);
                if (!stack.is(Items.PLAYER_HEAD)) continue;
                String name = XsdChat.clean(stack.getHoverName().getString()).trim();
                if (name.startsWith("Abiphone ")) return; // the shop, not the contact list
                if (!name.isEmpty()) found.put(name, skinOf(stack));
            }
        }
        boolean changed = false;
        for (Map.Entry<String, String> e : found.entrySet()) {
            Contact c = book.contacts.get(e.getKey());
            if (c != null && java.util.Objects.equals(c.skin, e.getValue())) continue;
            if (c == null) book.contacts.put(e.getKey(), c = new Contact());
            c.skin = e.getValue();
            c.head = null;
            changed = true;
        }
        if (changed) save();
    }

    private static String skinOf(ItemStack head) {
        ResolvableProfile p = head.get(DataComponents.PROFILE);
        if (p == null) return null;
        return p.partialProfile().properties().get("textures").stream().map(Property::value).findFirst().orElse(null);
    }

    private static ResolvableProfile head(Contact c) {
        if (c.head == null && c.skin != null) {
            c.head = ResolvableProfile.createResolved(new GameProfile(
                    UUID.nameUUIDFromBytes(c.skin.getBytes(StandardCharsets.UTF_8)), "contact",
                    new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", c.skin)))));
        }
        return c.head;
    }

    private static List<String> names() {
        List<String> out = new ArrayList<>();
        book.contacts.forEach((name, c) -> {
            if (page == Page.ALL || c.starred) out.add(name);
        });
        return out;
    }

    // ================================================================== keys

    private static boolean pressed(KeyMapping key) {
        boolean any = false;
        while (key.consumeClick()) any = true;
        return any;
    }

    static void tick(Minecraft mc) {
        // Always empty the click queues, so old presses don't act later.
        boolean up = pressed(Keys.dialUp), down = pressed(Keys.dialDown);
        boolean pageUp = pressed(Keys.dialPageUp), pageDown = pressed(Keys.dialPageDown);
        boolean left = pressed(Keys.dialLeft), right = pressed(Keys.dialRight), star = pressed(Keys.dialStar);
        long now = System.currentTimeMillis();
        if (!Feature.SPEED_DIAL.on() || mc.player == null || !Online.onHypixel()
                || page != Page.CLOSED && now - lastAction > HIDE_MS) {
            page = Page.CLOSED;
            return;
        }
        if (up || down || pageUp || pageDown || left || right || star) lastAction = now;

        switch (page) {
            case CLOSED -> {
                if (right) {
                    page = Page.MENU;
                    menuIndex = book.contacts.values().stream().anyMatch(c -> c.starred) ? 0 : 1;
                }
            }
            case MENU -> {
                if (up || down) menuIndex = 1 - menuIndex;
                if (left) page = Page.CLOSED;
                if (right) {
                    page = menuIndex == 0 ? Page.STARRED : Page.ALL;
                    index = 0;
                }
            }
            case STARRED, ALL -> {
                List<String> names = names();
                if (left) {
                    page = Page.MENU;
                    return;
                }
                if (names.isEmpty()) return;
                index = Math.floorMod(index + (down ? 1 : 0) - (up ? 1 : 0), names.size());
                if (pageDown) index = Math.min(names.size() - 1, index + VISIBLE);
                if (pageUp) index = Math.max(0, index - VISIBLE);
                String name = names.get(index);
                if (star) {
                    Contact c = book.contacts.get(name);
                    c.starred = !c.starred;
                    index = Math.max(0, Math.min(index, names().size() - 1));
                    save();
                } else if (right) {
                    page = Page.CLOSED;
                    mc.player.connection.sendCommand("call " + ChatRules.callName(name));
                }
            }
        }
    }

    // ================================================================== drawing

    private static void draw(GuiGraphicsExtractor g, Minecraft mc) {
        if (page == Page.CLOSED || mc.player == null) return;
        Font font = mc.font;
        List<String> names = page == Page.MENU ? List.of() : names();
        int rows = page == Page.MENU ? 2 : Math.max(1, Math.min(VISIBLE, names.size()));
        int h = 20 + rows * ROW_H + 16;
        int x = g.guiWidth() - WIDTH - 6, y = (g.guiHeight() - h) / 2;
        Draw.round(g, x, y, WIDTH, h, 8, 0xD0101418);
        Component title = Component.translatable(page == Page.MENU ? "macro_mod.dial.title"
                : page == Page.STARRED ? "macro_mod.dial.starred" : "macro_mod.dial.all");
        g.text(font, title, x + 8, y + 7, Draw.ACCENT, false);
        if (names.size() > VISIBLE) {
            String pos = (index + 1) + "/" + names.size();
            g.text(font, pos, x + WIDTH - 8 - font.width(pos), y + 7, Draw.DIM, false);
        }

        int ry = y + 20;
        if (page == Page.MENU) {
            for (int i = 0; i < 2; i++) {
                if (i == menuIndex) Draw.round(g, x + 4, ry, WIDTH - 8, ROW_H, 5, 0x5053BCF5);
                g.text(font, Component.translatable(i == 0 ? "macro_mod.dial.starred" : "macro_mod.dial.all"), x + 10, ry + 5, Draw.TEXT, false);
                ry += ROW_H;
            }
        } else if (names.isEmpty()) {
            g.text(font, Component.translatable(book.contacts.isEmpty() ? "macro_mod.dial.empty" : "macro_mod.dial.no_star"),
                    x + 8, ry + 5, Draw.DIM, false);
        } else {
            int first = Math.max(0, Math.min(index - VISIBLE / 2, names.size() - VISIBLE));
            for (int i = first; i < Math.min(names.size(), first + VISIBLE); i++) {
                Contact c = book.contacts.get(names.get(i));
                if (i == index) Draw.round(g, x + 4, ry, WIDTH - 8, ROW_H, 5, 0x5053BCF5);
                ResolvableProfile head = head(c);
                if (head != null) PlayerFaceExtractor.extractRenderState(g, head, x + 8, ry + 3, 12);
                g.text(font, Draw.fit(font, Component.literal(names.get(i)), WIDTH - 46), x + 25, ry + 5, Draw.TEXT, false);
                if (c.starred) g.text(font, "★", x + WIDTH - 17, ry + 5, Draw.WARN, false);
                ry += ROW_H;
            }
        }
        g.text(font, Component.translatable(page == Page.MENU ? "macro_mod.dial.hint.menu" : "macro_mod.dial.hint.list"),
                x + 8, y + h - 12, Draw.FAINT, false);
    }
}
