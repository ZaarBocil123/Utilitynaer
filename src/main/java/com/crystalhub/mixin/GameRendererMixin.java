package com.crystalhub.mixin;

import com.crystalhub.CrystalHubClient;
import com.crystalhub.modules.ZoomModule;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    // CallbackInfoReturnable<Object> keeps this independent of getFov returning float or double.
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void crystalhub$zoom(Camera camera, float tickDelta, boolean changingFov,
                                 CallbackInfoReturnable<Object> cir) {
        try {
            if (!changingFov) return; // do not zoom the hand projection
            ZoomModule zoom = CrystalHubClient.module(ZoomModule.class);
            if (zoom == null) return;
            float divisor = zoom.getDivisor();
            if (divisor <= 1.0001f) return;

            Object current = cir.getReturnValue();
            if (current instanceof Float f) {
                cir.setReturnValue((float) zoomFov(f, divisor));
            } else if (current instanceof Double d) {
                cir.setReturnValue(zoomFov(d, divisor));
            }
        } catch (Throwable ignored) {
            // never break rendering
        }
    }

    private static double zoomFov(double fovDegrees, float divisor) {
        double half = Math.toRadians(fovDegrees) / 2.0;
        return Math.toDegrees(2.0 * Math.atan(Math.tan(half) / divisor));
    }
}
