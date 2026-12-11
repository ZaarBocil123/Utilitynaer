package com.crystalhub.mixin;

import com.crystalhub.modules.XRayModule;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public abstract class BlockMixin {
    // 1.21.4 signature (confirmed from game log): shouldDrawSide(BlockState, BlockState, Direction)
    @Inject(method = "shouldDrawSide", at = @At("RETURN"), cancellable = true, require = 0)
    private static void crystalhub$xray(BlockState state, BlockState otherState, Direction side,
                                        CallbackInfoReturnable<Boolean> cir) {
        try {
            if (!XRayModule.isActive()) return;
            cir.setReturnValue(XRayModule.isVisible(state.getBlock()));
        } catch (Throwable ignored) {
            // never break chunk rendering
        }
    }
}
