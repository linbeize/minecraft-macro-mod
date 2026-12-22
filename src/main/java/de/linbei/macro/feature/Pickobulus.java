package de.linbei.macro.feature;

import de.linbei.macro.gui.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Shows which blocks the Pickobulus pickaxe ability would break, and its cooldown. */
final class Pickobulus {
    private static final double RANGE = 30;
    /** The projectile starts a little above the eyes. */
    private static final double START_UP = 0.53625, EYE_STANDING = 1.62, EYE_SNEAKING = 1.54;
    /** Used when the pickaxe does not say it. */
    private static final int USED_COOLDOWN_S = 120;

    /** Blocks {@code from} to {@code from + 5} on each axis. */
    private static BlockPos from;
    private static int blocks, glass, ice;
    private static ItemStack checkedStack;
    private static boolean holding;
    private static long readyAt;

    private Pickobulus() {}

    static boolean ready() {
        return System.currentTimeMillis() >= readyAt;
    }

    static void onChat(String line) {
        if (line.startsWith("You used your Pickobulus Pickaxe Ability!")) {
            LocalPlayer player = Minecraft.getInstance().player;
            int s = player == null ? USED_COOLDOWN_S : ChatRules.cooldown(SkyblockItems.lore(player.getMainHandItem()), USED_COOLDOWN_S);
            readyAt = System.currentTimeMillis() + s * 1000L;
        } else if (line.startsWith("Pickobulus is now available!")) {
            readyAt = 0;
        } else {
            int s = ChatRules.pickaxeCooldown(line);
            if (s >= 0) readyAt = System.currentTimeMillis() + s * 1000L;
        }
    }

    static void onWorldChanged() {
        from = null;
        readyAt = 0;
    }

    static void tick(Minecraft mc) {
        from = null;
        LocalPlayer player = mc.player;
        if (!Feature.PICKOBULUS.on() || player == null || mc.level == null) return;
        ItemStack stack = player.getMainHandItem();
        if (stack != checkedStack) {
            checkedStack = stack;
            holding = SkyblockItems.lore(stack).stream().anyMatch(l -> l.startsWith("Ability: Pickobulus"));
        }
        if (!holding) return;

        Vec3 start = player.position().add(0, START_UP + (player.isCrouching() ? EYE_SNEAKING : EYE_STANDING), 0);
        Vec3 end = start.add(player.getLookAngle().scale(RANGE));
        BlockHitResult hit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos p = hit.getBlockPos().offset(-3, -3, -3);
        int b = 0, g = 0, i = 0;
        for (BlockPos q : BlockPos.betweenClosed(p, p.offset(5, 5, 5))) {
            BlockState state = mc.level.getBlockState(q);
            if (state.isAir()) continue;
            String id = state.getBlock().getDescriptionId();
            if (state.is(BlockTags.ICE)) i++;
            else if (id.contains("glass")) g++;
            else b++;
        }
        blocks = b;
        glass = g;
        ice = i;
        from = p.immutable();
        // The tick handler runs inside vanilla's per-tick gizmo collection; it shows this until the next tick.
        int color = ready() ? 0x53BCF5 : 0xFF6B6B;
        Gizmos.cuboid(new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 6, p.getY() + 6, p.getZ() + 6).inflate(0.01),
                GizmoStyle.strokeAndFill(0xFF000000 | color, 2.5f, 0x30000000 | color));
    }

    static Notices.Notice notice(long now) {
        if (from == null) return null;
        return new Notices.Notice(Notices.Level.BACKGROUND, Component.translatable("macro_mod.notice.pickobulus"),
                Component.translatable("macro_mod.notice.pickobulus.detail", blocks, glass, ice), -1);
    }

    static void addRow(List<ActiveList.Row> rows, long now) {
        if (!Feature.PICKOBULUS.on()) return;
        rows.add(new ActiveList.Row(Component.translatable(Feature.PICKOBULUS.titleKey()),
                ready() ? Component.literal("OK") : Component.literal(ChatRules.duration(readyAt - now)),
                ready() ? Draw.GOOD : Draw.WARN));
    }
}
