package de.linbei.macro.online;

import de.linbei.macro.MacroModClient;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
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

import java.util.EnumMap;
import java.util.Map;

/**
 * Highlights Glacite Mineshaft corpses (armor stands wearing a corpse helmet) and Littlefoot with
 * the vanilla glowing outline, which is visible through walls. Idea and helmet ids from Skydiao
 * (which took them from Skyblocker). Corpses you right-click are treated as looted and un-highlighted.
 */
public final class MineshaftCorpses {
    enum Type {
        LAPIS("LAPIS_ARMOR_HELMET", ChatFormatting.BLUE, 0x5555FF),
        UMBER("ARMOR_OF_YOG_HELMET", ChatFormatting.GOLD, 0xFFAA00),
        TUNGSTEN("MINERAL_HELMET", ChatFormatting.GRAY, 0xAAAAAA),
        VANGUARD("VANGUARD_HELMET", ChatFormatting.AQUA, 0x55FFFF);

        final String helmetId;
        final ChatFormatting color;
        /** Outline RGB (same as the chat colour; ChatFormatting.getColor() is gone in 26.2+). */
        final int rgb;

        Type(String helmetId, ChatFormatting color, int rgb) {
            this.rgb = rgb;
            this.helmetId = helmetId;
            this.color = color;
        }
    }

    private static final int LITTLEFOOT_COLOR = 0x00FFFF;

    /** entity id → outline RGB, read from the render thread via the mixin. */
    private static volatile Int2IntMap glow = new Int2IntOpenHashMap();
    private static final Map<Integer, Type> corpses = new java.util.HashMap<>();
    private static final IntSet looted = new IntOpenHashSet();
    private static boolean reported;
    private static int scanTimer;

    private MineshaftCorpses() {}

    /** Outline colour for this entity, or -1 if it should not be highlighted. */
    public static int glowColor(Entity e) {
        Int2IntMap g = glow;
        return g.isEmpty() ? -1 : g.getOrDefault(e.getId(), -1);
    }

    static void onWorldChanged() {
        corpses.clear();
        looted.clear();
        glow = new Int2IntOpenHashMap();
        reported = false;
    }

    static void tick(Minecraft mc) {
        if (!MacroModClient.settings().corpseHighlight || mc.level == null || mc.player == null || !HypixelLocation.inMineshaft()) {
            if (!glow.isEmpty()) glow = new Int2IntOpenHashMap();
            return;
        }

        // Right-clicking a corpse loots it.
        if (mc.options.keyUse.isDown() && mc.hitResult instanceof EntityHitResult hit && corpses.containsKey(hit.getEntity().getId())) {
            if (looted.add(hit.getEntity().getId())) rebuildGlow(mc);
        }

        if (++scanTimer < 10) return;
        scanTimer = 0;

        Int2IntOpenHashMap littlefoot = new Int2IntOpenHashMap();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof ArmorStand stand) {
                if (corpses.containsKey(stand.getId())) continue;
                String id = skyblockId(stand.getItemBySlot(EquipmentSlot.HEAD));
                for (Type t : Type.values()) {
                    if (t.helmetId.equals(id)) corpses.put(stand.getId(), t);
                }
            } else if (e instanceof RemotePlayer p && p.getName().getString().trim().equalsIgnoreCase("Littlefoot")) {
                littlefoot.put(p.getId(), LITTLEFOOT_COLOR);
            }
        }
        corpses.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        rebuildGlow(mc, littlefoot);

        // Once the shaft has loaded, say what is in it.
        if (!reported && !corpses.isEmpty() && mc.player.tickCount > 60) {
            reported = true;
            Map<Type, Integer> count = new EnumMap<>(Type.class);
            corpses.values().forEach(t -> count.merge(t, 1, Integer::sum));
            MutableComponent line = Component.translatable("macro_mod.corpse.found").withStyle(ChatFormatting.GREEN);
            count.forEach((t, n) -> line.append(Component.literal(" " + n + " " + t.name()).withStyle(t.color)));
            XsdChat.print(line);
        }
    }

    private static void rebuildGlow(Minecraft mc) {
        Int2IntOpenHashMap keep = new Int2IntOpenHashMap();
        glow.int2IntEntrySet().forEach(e -> {
            if (e.getIntValue() == LITTLEFOOT_COLOR) keep.put(e.getIntKey(), LITTLEFOOT_COLOR);
        });
        rebuildGlow(mc, keep);
    }

    private static void rebuildGlow(Minecraft mc, Int2IntOpenHashMap base) {
        Int2IntOpenHashMap next = new Int2IntOpenHashMap(base);
        corpses.forEach((id, t) -> {
            if (!looted.contains(id)) next.put(id.intValue(), t.rgb);
        });
        glow = next;
    }

    private static String skyblockId(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("id", "");
    }
}
