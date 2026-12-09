package com.utilitynaer.mixin;

import com.utilitynaer.UtilityNaerClient;
import net.minecraft.client.Mouse;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public abstract class MouseMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true, require = 0)
    private void utilitynaer$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (UtilityNaerClient.zooming && vertical != 0) {
            UtilityNaerClient.zoomFactor = MathHelper.clamp(UtilityNaerClient.zoomFactor + Math.signum(vertical) * 0.5, 1.5, 30.0);
            ci.cancel();
        }
    }
}
