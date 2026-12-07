package com.minephone.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void minephone$start(float pt, long nanos, boolean render, CallbackInfo ci) { com.minephone.client.ClientSetup.frameStart(); }

    @Inject(method = "render", at = @At("TAIL"))
    private void minephone$end(float pt, long nanos, boolean render, CallbackInfo ci) {
        com.minephone.client.ClientSetup.frameEnd();
        com.minephone.client.HeldPhoneScreen.refresh();
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void minephone$fov(net.minecraft.client.Camera c, float pt, boolean b, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(com.minephone.client.ClientSetup.fov(cir.getReturnValue()));
    }
}
