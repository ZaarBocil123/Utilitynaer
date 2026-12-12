package com.crystalhub.mixin;

import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
    @Accessor("itemUseCooldown")
    int crystalhub$getItemUseCooldown();

    @Accessor("itemUseCooldown")
    void crystalhub$setItemUseCooldown(int value);

    /** Used by Auto Crystal (Fake Punch) like the reference does with {@code mc.attackCooldown}. */
    @Accessor("attackCooldown")
    void crystalhub$setAttackCooldown(int value);
}
