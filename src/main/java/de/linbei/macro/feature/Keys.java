package de.linbei.macro.feature;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

/** Key mappings of the features. Saved by vanilla in options.txt, like the macro hotkeys. */
public final class Keys {
    public static KeyMapping dayViewer, pickobulus, ghostPickaxe;
    public static KeyMapping dialUp, dialDown, dialPageUp, dialPageDown, dialLeft, dialRight, dialStar;
    public static KeyMapping tooltipUp, tooltipDown, tooltipLeft, tooltipRight, tooltipReset;

    private static KeyMapping.Category category;

    private Keys() {}

    static void register(KeyMapping.Category c) {
        category = c;
        int none = InputConstants.UNKNOWN.getValue();
        dayViewer = key("day_viewer", none);
        pickobulus = key("pickobulus", none);
        ghostPickaxe = key("ghost_pickaxe", none);
        dialUp = key("dial_up", InputConstants.KEY_UP);
        dialDown = key("dial_down", InputConstants.KEY_DOWN);
        dialPageUp = key("dial_page_up", InputConstants.KEY_PAGEUP);
        dialPageDown = key("dial_page_down", InputConstants.KEY_PAGEDOWN);
        dialLeft = key("dial_left", InputConstants.KEY_LEFT);
        dialRight = key("dial_right", InputConstants.KEY_RIGHT);
        dialStar = key("dial_star", InputConstants.KEY_RETURN);
        tooltipUp = key("tooltip_up", none);
        tooltipDown = key("tooltip_down", none);
        tooltipLeft = key("tooltip_left", none);
        tooltipRight = key("tooltip_right", none);
        tooltipReset = key("tooltip_reset", none);
    }

    private static KeyMapping key(String id, int key) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.macro_mod." + id, key, category));
    }
}
