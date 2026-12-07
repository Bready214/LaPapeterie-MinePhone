package com.minephone.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void minephone$attack(CallbackInfoReturnable<Boolean> cir) {
        if (com.minephone.client.ClientSetup.click(true)) cir.setReturnValue(false);
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void minephone$use(CallbackInfo ci) {
        if (com.minephone.client.ClientSetup.click(false)) ci.cancel();
    }

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void minephone$screen(Screen s, CallbackInfo ci) {
        if (com.minephone.client.ClientSetup.screen(s)) ci.cancel();
    }
}
