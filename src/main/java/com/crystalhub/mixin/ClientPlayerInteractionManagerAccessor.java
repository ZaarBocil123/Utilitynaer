package com.crystalhub.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPlayerInteractionManager.class)
public interface ClientPlayerInteractionManagerAccessor {
    @Accessor("blockBreakingCooldown")
    int crystalhub$getBlockBreakingCooldown();

    @Accessor("blockBreakingCooldown")
    void crystalhub$setBlockBreakingCooldown(int value);
}
