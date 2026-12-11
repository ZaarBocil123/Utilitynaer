package com.crystalhub.mixin;

import com.crystalhub.CrystalHubClient;
import com.crystalhub.modules.FreecamModule;
import com.crystalhub.modules.ZoomModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {

    /** Freecam: mouse input rotates the camera instead of the player. */
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private void crystalhub$freecamLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if (!FreecamModule.isActive()) return;
        if ((Object) this != MinecraftClient.getInstance().player) return;
        FreecamModule fc = CrystalHubClient.module(FreecamModule.class);
        if (fc == null) return;
        fc.rotate(cursorDeltaX, cursorDeltaY);
        ci.cancel();
    }

    /** Zoom: lower mouse sensitivity while zoomed in. */
    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private double crystalhub$zoomX(double value) {
        return crystalhub$scale(value);
    }

    @ModifyVariable(method = "changeLookDirection", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private double crystalhub$zoomY(double value) {
        return crystalhub$scale(value);
    }

    private double crystalhub$scale(double value) {
        if ((Object) this != MinecraftClient.getInstance().player) return value;
        ZoomModule zoom = CrystalHubClient.module(ZoomModule.class);
        return zoom == null ? value : value * zoom.getSensitivityScale();
    }
}
