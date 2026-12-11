package com.crystalhub.mixin;

import com.crystalhub.CrystalHubClient;
import com.crystalhub.modules.FreecamModule;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void crystalhub$freecam(BlockView area, Entity focusedEntity, boolean thirdPerson,
                                    boolean inverseView, float tickDelta, CallbackInfo ci) {
        try {
            if (!FreecamModule.isActive()) return;
            FreecamModule fc = CrystalHubClient.module(FreecamModule.class);
            if (fc == null) return;
            this.setRotation(fc.getYaw(), fc.getPitch());
            this.setPos(fc.getX(tickDelta), fc.getY(tickDelta), fc.getZ(tickDelta));
        } catch (Throwable ignored) {
            // never break rendering
        }
    }

    /** Makes the real player model visible while the camera is detached. */
    @Inject(method = "isThirdPerson", at = @At("RETURN"), cancellable = true, require = 0)
    private void crystalhub$showPlayer(CallbackInfoReturnable<Boolean> cir) {
        if (FreecamModule.isActive()) cir.setReturnValue(true);
    }
}
