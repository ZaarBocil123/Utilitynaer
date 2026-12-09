package com.utilitynaer.mixin;

import com.utilitynaer.UtilityNaerClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
    @Inject(method = "isPressed", at = @At("HEAD"), cancellable = true)
    private void utilitynaer$blockPressed(CallbackInfoReturnable<Boolean> cir) {
        if (utilitynaer$blocked((KeyBinding) (Object) this)) cir.setReturnValue(false);
    }

    @Inject(method = "wasPressed", at = @At("HEAD"), cancellable = true)
    private void utilitynaer$blockWasPressed(CallbackInfoReturnable<Boolean> cir) {
        if (utilitynaer$blocked((KeyBinding) (Object) this)) cir.setReturnValue(false);
    }

    private static boolean utilitynaer$blocked(KeyBinding k) {
        if (!UtilityNaerClient.freecam) return false;
        GameOptions o = MinecraftClient.getInstance().options;
        return k == o.forwardKey || k == o.backKey || k == o.leftKey || k == o.rightKey
                || k == o.jumpKey || k == o.sneakKey || k == o.sprintKey
                || k == o.attackKey || k == o.useKey;
    }
}
