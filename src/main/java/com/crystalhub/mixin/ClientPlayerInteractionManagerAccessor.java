package com.crystalhub.mixin;

import net.minecraft.client.network.ClientPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientPlayerInteractionManager.class)
public interface ClientPlayerInteractionManagerAccessor {
    @Accessor("blockBreakingCooldown")
    int crystalhub$getBlockBreakingCooldown();

    @Accessor("blockBreakingCooldown")
    void crystalhub$setBlockBreakingCooldown(int value);

    /** Same invoker the reference uses to sync the selected hotbar slot (Anti-Weakness). */
    @Invoker("syncSelectedSlot")
    void crystalhub$syncSelectedSlot();
}
