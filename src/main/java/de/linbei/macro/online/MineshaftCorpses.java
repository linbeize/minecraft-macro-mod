package de.linbei.macro.online;

import com.mojang.blaze3d.vertex.PoseStack;
import de.linbei.macro.MacroModClient;
import de.linbei.macro.render.ThroughWallsRenderer;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.HashMap;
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
    private static int scanTimer;

    private MineshaftCorpses() {}

    static void register() {
        ThroughWallsRenderer.init();
        LevelRenderEvents.END_MAIN.register(MineshaftCorpses::render);
    }

    private static boolean active(Minecraft mc) {
        return MacroModClient.settings().corpseHighlight && mc.level != null && mc.player != null && HypixelLocation.inMineshaft();
    }

    static void onWorldChanged() {
        corpses.clear();
        looted.clear();
        littlefoot.clear();
        reported = false;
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
                String id = skyblockId(stand.getItemBySlot(EquipmentSlot.HEAD));
                for (Type t : Type.values()) {
                    if (t.helmetId.equals(id)) corpses.put(stand.getId(), t);
                }
            } else if (e instanceof RemotePlayer p && p.getName().getString().trim().equalsIgnoreCase("Littlefoot")) {
                littlefoot.add(p.getId());
            }
        }
        corpses.keySet().removeIf(id -> mc.level.getEntity(id) == null);
        littlefoot.removeIf(id -> mc.level.getEntity(id) == null);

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

    private static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc) || (corpses.isEmpty() && littlefoot.isEmpty())) return;
        PoseStack pose = context.poseStack();
        if (pose == null) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        corpses.forEach((id, type) -> {
            if (looted.contains(id.intValue())) return;
            Entity e = mc.level.getEntity(id);
            if (e != null) drawBox(pose, camera, e, pt, type.rgb, e.distanceTo(mc.player) > NEAR);
        });
        for (int id : littlefoot) {
            Entity e = mc.level.getEntity(id);
            if (e == null) continue;
            drawBox(pose, camera, e, pt, LITTLEFOOT_RGB, false);
            Entity cam = mc.getCameraEntity() != null ? mc.getCameraEntity() : mc.player;
            Vec3 from = cam.getPosition(pt).add(cam.getForward()).add(0, cam.getEyeHeight(), 0);
            ThroughWallsRenderer.line(pose, camera, from, lerp(e, pt), 0, 1, 1, 1);
        }
        ThroughWallsRenderer.flush();
    }

    private static void drawBox(PoseStack pose, Vec3 camera, Entity e, float pt, int rgb, boolean marker) {
        float r = (rgb >> 16 & 0xFF) / 255f, g = (rgb >> 8 & 0xFF) / 255f, b = (rgb & 0xFF) / 255f;
        Vec3 p = lerp(e, pt);
        if (marker) {
            ThroughWallsRenderer.box(pose, camera, p.x - 0.51, p.y - 0.01, p.z - 0.51, p.x + 0.51, p.y + 1.01, p.z + 0.51, r, g, b, 1);
        } else {
            AABB bb = e.getBoundingBox();
            double hw = bb.getXsize() / 2, h = bb.getYsize();
            ThroughWallsRenderer.box(pose, camera, p.x - hw, p.y, p.z - hw, p.x + hw, p.y + h, p.z + hw, r, g, b, 1);
        }
    }

    private static Vec3 lerp(Entity e, float pt) {
        return new Vec3(Mth.lerp(pt, e.xo, e.getX()), Mth.lerp(pt, e.yo, e.getY()), Mth.lerp(pt, e.zo, e.getZ()));
    }

    private static String skyblockId(ItemStack stack) {
        if (stack.isEmpty()) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("id", "");
    }
}
