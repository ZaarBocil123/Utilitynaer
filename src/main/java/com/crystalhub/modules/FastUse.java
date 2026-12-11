package com.crystalhub.modules;

import com.crystalhub.mixin.ClientPlayerInteractionManagerAccessor;
import com.crystalhub.mixin.MinecraftClientAccessor;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/** Shared helpers for the "Fast*" modules. Only touches client-side cooldown counters. */
final class FastUse {
    private FastUse() {}

    static boolean holding(MinecraftClient mc, boolean includeOffhand, Item... items) {
        if (mc.player == null) return false;
        for (Item item : items) {
            if (mc.player.getMainHandStack().isOf(item)) return true;
            if (includeOffhand && mc.player.getOffHandStack().isOf(item)) return true;
        }
        return false;
    }

    /** Lowers the right-click repeat delay (vanilla: 4 ticks) to at most {@code delay}. */
    static void limitUseCooldown(MinecraftClient mc, int delay) {
        MinecraftClientAccessor acc = (MinecraftClientAccessor) mc;
        if (acc.crystalhub$getItemUseCooldown() > delay) acc.crystalhub$setItemUseCooldown(delay);
    }

    /** Lowers the delay between two consecutive block breaks (vanilla: 5 ticks). */
    static void limitBreakCooldown(MinecraftClient mc, int delay) {
        if (mc.interactionManager == null) return;
        ClientPlayerInteractionManagerAccessor acc = (ClientPlayerInteractionManagerAccessor) mc.interactionManager;
        if (acc.crystalhub$getBlockBreakingCooldown() > delay) acc.crystalhub$setBlockBreakingCooldown(delay);
    }

    static BlockState targetedBlock(MinecraftClient mc) {
        HitResult hit = mc.crosshairTarget;
        if (mc.world != null && hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            return mc.world.getBlockState(bhr.getBlockPos());
        }
        return null;
    }
}
