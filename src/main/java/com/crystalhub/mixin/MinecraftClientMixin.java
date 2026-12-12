package com.crystalhub.mixin;

import com.crystalhub.CrystalHubClient;
import com.crystalhub.modules.AutoCrystalModule;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mirrors the reference's {@code doItemUse} hook: while Auto Crystal is crystalling, the vanilla
 * right-click on Obsidian/Bedrock is cancelled so the module's own placement is not doubled.
 */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void crystalhub$onItemUse(CallbackInfo ci) {
        AutoCrystalModule ac = CrystalHubClient.module(AutoCrystalModule.class);
        if (ac != null && ac.isEnabled() && ac.shouldCancelItemUse()) ci.cancel();
    }
}
