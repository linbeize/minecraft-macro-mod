package de.linbei.macro.online;

import net.minecraft.client.Minecraft;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.BooleanSupplier;

/** Tiny client-thread scheduler for timed command sequences (no background threads touching the game). */
final class Tasks {
    /** One step: wait {@code delayMs}, then run. Returning false from a step cancels the rest. */
    record Step(long delayMs, BooleanSupplier action) {}

    private static final Deque<Step> queue = new ArrayDeque<>();
    private static long nextAt;

    private Tasks() {}

    static boolean busy() {
        return !queue.isEmpty();
    }

    static void run(Step... steps) {
        if (queue.isEmpty()) nextAt = System.currentTimeMillis() + steps[0].delayMs();
        for (Step s : steps) queue.addLast(s);
    }

    static void cancel() {
        queue.clear();
    }

    static void tick() {
        while (!queue.isEmpty() && System.currentTimeMillis() >= nextAt) {
            Step s = queue.pollFirst();
            if (!s.action().getAsBoolean()) {
                queue.clear();
                return;
            }
            if (!queue.isEmpty()) nextAt = System.currentTimeMillis() + queue.peekFirst().delayMs();
        }
    }

    /** Sends "/cmd" as the player; shows it in chat so automation is never silent. */
    static boolean command(String cmd) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        XsdChat.print(net.minecraft.network.chat.Component.translatable("macro_mod.shaft.running_cmd", "/" + cmd)
                .withStyle(net.minecraft.ChatFormatting.GRAY));
        mc.player.connection.sendCommand(cmd);
        return true;
    }
}
