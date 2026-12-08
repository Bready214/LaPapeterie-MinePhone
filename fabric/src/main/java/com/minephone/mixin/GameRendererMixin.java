package com.minephone.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void minephone$start(float pt, long nanos, boolean render, CallbackInfo ci) { com.minephone.client.ClientSetup.frameStart(); }

    @Inject(method = "render", at = @At("TAIL"))
    private void minephone$end(float pt, long nanos, boolean render, CallbackInfo ci) {
        com.minephone.client.ClientSetup.frameEnd();
        com.minephone.client.HeldPhoneScreen.refresh();
    }

    // sur la matrice de projection plutôt que getFov : d'autres mods du pack réécrivent getFov après nous
    @org.spongepowered.asm.mixin.injection.ModifyVariable(method = "getProjectionMatrix", at = @At("HEAD"), argsOnly = true)
    private double minephone$fov(double fov) {
        return com.minephone.client.ClientSetup.fov(fov);
    }
}
