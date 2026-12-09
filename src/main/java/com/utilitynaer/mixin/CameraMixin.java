package com.utilitynaer.mixin;

import com.utilitynaer.UtilityNaerClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    private boolean thirdPerson;

    @Inject(method = "update", at = @At("RETURN"))
    private void utilitynaer$freecam(BlockView area, Entity focusedEntity, boolean tp, boolean inverseView, float tickDelta, CallbackInfo ci) {
        if (!UtilityNaerClient.freecam) return;
        double x = MathHelper.lerp(tickDelta, UtilityNaerClient.pfx, UtilityNaerClient.fx);
        double y = MathHelper.lerp(tickDelta, UtilityNaerClient.pfy, UtilityNaerClient.fy);
        double z = MathHelper.lerp(tickDelta, UtilityNaerClient.pfz, UtilityNaerClient.fz);
        this.setPos(x, y, z);
        this.setRotation(UtilityNaerClient.fyaw, UtilityNaerClient.fpitch);
        this.thirdPerson = true;
    }
}
