package de.linbei.macro.feature;

import de.linbei.macro.online.XsdChat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

/** Reads SkyBlock data from item stacks. */
public final class SkyblockItems {
    private SkyblockItems() {}

    /** SkyBlock item id such as "DUNGEONBREAKER"; empty for other items. */
    public static String id(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || data.isEmpty() ? "" : data.copyTag().getStringOr("id", "");
    }

    /** Lore lines without formatting. */
    public static List<String> lore(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return List.of();
        ItemLore lore = stack.get(DataComponents.LORE);
        return lore == null ? List.of() : lore.lines().stream().map(c -> XsdChat.clean(c.getString())).toList();
    }

    public static boolean loreContains(ItemStack stack, String text) {
        return lore(stack).stream().anyMatch(l -> l.contains(text));
    }
}
