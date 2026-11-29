package de.linbei.macro.render;

import net.minecraft.world.entity.Entity;

/**
 * Something to mark in the world through walls (drawn by the version-specific
 * {@code de.linbei.macro.compat.WorldMarkers}).
 *
 * @param smallBox draw a fixed 1x1 marker instead of the entity's hitbox (far-away entities)
 * @param tracer   also draw a line from the crosshair to the entity
 */
public record Marker(Entity entity, int rgb, boolean smallBox, boolean tracer) {}
