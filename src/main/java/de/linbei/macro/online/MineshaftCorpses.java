package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import de.linbei.macro.compat.WorldMarkers;
import de.linbei.macro.render.Marker;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Glacite Mineshaft corpses (armor stands wearing a corpse helmet) and Littlefoot, drawn like
 * Skydiao's Mineshaft helper: an outlined, translucent box visible through walls (the real hitbox
 * within 6 blocks, a 1x1 marker further away) and a tracer line to Littlefoot. Helmet ids come
 * from Skydiao (which took them from Skyblocker). Corpses you right-click count as looted.
 */
public final class MineshaftCorpses {
    enum Type {
        LAPIS("LAPIS_ARMOR_HELMET", ChatFormatting.BLUE, 0x5555FF),
        UMBER("ARMOR_OF_YOG_HELMET", ChatFormatting.GOLD, 0xFFAA00),
        TUNGSTEN("MINERAL_HELMET", ChatFormatting.GRAY, 0xAAAAAA),
        VANGUARD("VANGUARD_HELMET", ChatFormatting.AQUA, 0x55FFFF);

        final String helmetId;
        final ChatFormatting color;
        /** Box RGB (same as the chat colour; ChatFormatting.getColor() is gone in 26.2+). */
        final int rgb;

        Type(String helmetId, ChatFormatting color, int rgb) {
            this.helmetId = helmetId;
            this.color = color;
            this.rgb = rgb;
        }
    }

    private static final int LITTLEFOOT_RGB = 0x00FFFF;
    private static final double NEAR = 6;

    private static final Map<Integer, Type> corpses = new HashMap<>();
    private static final IntSet looted = new IntOpenHashSet();
    private static final IntSet littlefoot = new IntOpenHashSet();
    private static boolean reported;
    private static List<MineshaftShare.Corpse> lastTab = List.of();
    private static int stableReads;
    private static int scanTimer;

    private MineshaftCorpses() {}

    static void register() {
        WorldMarkers.register(MineshaftCorpses::markers);
    }

    /** What to draw this frame (render thread; the maps are only changed on the client thread). */
    private static List<Marker> markers() {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || (corpses.isEmpty() && littlefoot.isEmpty())) return List.of();
        List<Marker> out = new ArrayList<>();
        corpses.forEach((id, type) -> {
            if (looted.contains(id.intValue())) return;
            Entity e = mc.level.getEntity(id);
            if (e != null) out.add(new Marker(e, type.rgb, e.distanceTo(mc.player) > NEAR, false));
        });
        for (int id : littlefoot) {
            Entity e = mc.level.getEntity(id);
            if (e != null) out.add(new Marker(e, LITTLEFOOT_RGB, false, true));
        }
        return out;
    }

    private static boolean active(Minecraft mc) {
        return MacroModClient.settings().corpseHighlight && mc.level != null && mc.player != null && HypixelLocation.inMineshaft();
    }

    static void onWorldChanged() {
        corpses.clear();
        looted.clear();
        littlefoot.clear();
        reported = false;
        lastTab = List.of();
        stableReads = 0;
    }

    static void tick(Minecraft mc) {
        if (!active(mc)) return;

        // Right-clicking a corpse loots it.
        if (mc.options.keyUse.isDown() && mc.hitResult instanceof EntityHitResult hit && corpses.containsKey(hit.getEntity().getId())) {
            looted.add(hit.getEntity().getId());
        }

        if (++scanTimer < 10) return;
        scanTimer = 0;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand stand) {
                if (corpses.containsKey(stand.getId())) continue;
                Type t = corpseType(stand);
                if (t != null) corpses.put(stand.getId(), t);
            } else if (e instanceof RemotePlayer p && p.getName().getString().trim().equalsIgnoreCase("Littlefoot")) {
                littlefoot.add(p.getId());
            }
        }
        corpses.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        littlefoot.removeIf(id -> mc.level.getEntity(id) == null);

        if (!reported) report(mc);
    }

    /**
     * Says once what is in the shaft. Counts come from the tab list, which lists every corpse;
     * armor stands only exist client-side once they're within entity range, so counting those
     * missed far-away corpses. Vanguard shafts have no corpse lines in tab: fall back to stands.
     */
    private static void report(Minecraft mc) {
        List<MineshaftShare.Corpse> tab = MineshaftShare.readCorpses(mc);
        MutableComponent counts = Component.empty();
        int total;
        if (!tab.isEmpty()) {
            stableReads = tab.equals(lastTab) ? stableReads + 1 : 0;
            lastTab = tab;
            if (stableReads < 2) return; // wait until the tab list stops changing
            Map<MineshaftShare.Corpse, Integer> count = new EnumMap<>(MineshaftShare.Corpse.class);
            tab.forEach(c -> count.merge(c, 1, Integer::sum));
            count.forEach((c, n) -> counts.append(Component.literal(" " + n + " " + c.name()).withStyle(c.color)));
            total = tab.size();
        } else {
            if (corpses.isEmpty() || mc.player.tickCount < 200) return;
            Map<Type, Integer> count = new EnumMap<>(Type.class);
            corpses.values().forEach(t -> count.merge(t, 1, Integer::sum));
            count.forEach((t, n) -> counts.append(Component.literal(" " + n + " " + t.name()).withStyle(t.color)));
            total = corpses.size();
        }
        reported = true;
        MutableComponent line = Component.translatable("macro_mod.corpse.found").withStyle(ChatFormatting.GREEN).append(counts);
        if (corpses.size() < total) {
            line.append(Component.literal(" "))
                    .append(Component.translatable("macro_mod.corpse.marked", corpses.size()).withStyle(ChatFormatting.GRAY));
        }
        XsdChat.print(line);
    }

    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** By SkyBlock item id of the helmet; if the item carries no id, by the armor's name. */
    private static Type corpseType(ArmorStand stand) {
        String id = skyblockId(stand.getItemBySlot(EquipmentSlot.HEAD));
        for (Type t : Type.values()) {
            if (t.helmetId.equals(id)) return t;
        }
        for (EquipmentSlot slot : ARMOR) {
            ItemStack s = stand.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            String name = XsdChat.clean(s.getHoverName().getString()).toLowerCase(java.util.Locale.ROOT);
            if (name.contains("lapis")) return Type.LAPIS;
            if (name.contains("yog")) return Type.UMBER;
            if (name.contains("mineral")) return Type.TUNGSTEN;
            if (name.contains("vanguard")) return Type.VANGUARD;
        }
        return null;
    }

    /** /mmacro shaft debug: why corpses are (not) found. */
    static List<Component> debug() {
        Minecraft mc = Minecraft.getInstance();
        List<Component> out = new ArrayList<>();
        out.add(Component.literal("corpseHighlight=" + MacroModClient.settings().corpseHighlight
                + " locraw=" + HypixelLocation.gameType() + "/" + HypixelLocation.mode()
                + " sidebarShaft=" + HypixelLocation.sidebarSaysMineshaft()
                + " tabArea=" + HypixelLocation.tabArea() + " miningArea=" + HypixelLocation.inMiningArea() + " dungeon=" + HypixelLocation.inDungeon()
                + " shaftCode=" + MineshaftShare.detectShaft(mc)
                + " inMineshaft=" + HypixelLocation.inMineshaft()));
        out.add(Component.literal("corpses=" + corpses.size() + " looted=" + looted.size() + " littlefoot=" + littlefoot.size()
                + " renderer=" + de.linbei.macro.compat.WorldMarkers.SUPPORTED));
        if (mc.level == null || mc.player == null) return out;
        List<ArmorStand> stands = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand a && a.distanceTo(mc.player) < 48) stands.add(a);
        }
        stands.sort(java.util.Comparator.comparingDouble(a -> a.distanceTo(mc.player)));
        out.add(Component.literal("armor stands within 48: " + stands.size()));
        for (ArmorStand a : stands.subList(0, Math.min(8, stands.size()))) {
            StringBuilder sb = new StringBuilder(String.format(java.util.Locale.ROOT, " %.0fm", a.distanceTo(mc.player)));
            for (EquipmentSlot slot : ARMOR) {
                ItemStack s = a.getItemBySlot(slot);
                if (s.isEmpty()) continue;
                sb.append(" | ").append(slot.getName()).append(": ")
                        .append(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath())
                        .append(" id=").append(skyblockId(s))
                        .append(" \"").append(XsdChat.clean(s.getHoverName().getString())).append('"');
            }
            Type t = corpseType(a);
            sb.append(" -> ").append(t == null ? "-" : t.name());
            out.add(Component.literal(sb.toString()));
        }
        return out;
    }

    private static String skyblockId(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("id", "");
    }
}
