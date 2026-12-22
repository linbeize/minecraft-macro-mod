package de.linbei.macro.feature;

import de.linbei.macro.online.Online;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Dungeonbreaker helpers: hold a key in a dungeon to have the Dungeonbreaker in hand, back to the
 * previous slot on release. Also knows whether it is held, for the zero-ping patch.
 */
public final class GhostPickaxe {
    private static int previousSlot = -1;
    private static int pickaxeSlot = -1;
    private static volatile boolean holdingInDungeon;

    private GhostPickaxe() {}

    private static boolean isDungeonbreaker(ItemStack s) {
        return s.is(Items.DIAMOND_PICKAXE) && "DUNGEONBREAKER".equals(SkyblockItems.id(s));
    }

    /** The server applies mining fatigue to the Dungeonbreaker, but breaks its blocks instantly. */
    public static boolean ignoreMiningFatigue() {
        return holdingInDungeon && Feature.ZERO_PING_BREAKER.on();
    }

    static boolean active() {
        return previousSlot >= 0;
    }

    static void tick(Minecraft mc, KeyMapping key) {
        if (mc.player == null) {
            previousSlot = -1;
            holdingInDungeon = false;
            return;
        }
        Inventory inv = mc.player.getInventory();
        boolean dungeon = Online.inDungeon();
        boolean want = Feature.GHOST_PICKAXE.on() && dungeon && key.isDown();
        if (want && previousSlot < 0) {
            for (int i = 0; i < Inventory.getSelectionSize(); i++) {
                if (!isDungeonbreaker(inv.getItem(i))) continue;
                if (i == inv.getSelectedSlot()) break; // already in hand
                previousSlot = inv.getSelectedSlot();
                pickaxeSlot = i;
                inv.setSelectedSlot(i);
                break;
            }
        } else if (!want && previousSlot >= 0) {
            // Leave it alone if the player picked another slot in the meantime.
            if (inv.getSelectedSlot() == pickaxeSlot) inv.setSelectedSlot(previousSlot);
            previousSlot = -1;
        }
        holdingInDungeon = dungeon && isDungeonbreaker(inv.getSelectedItem());
    }
}
