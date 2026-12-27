package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.CaptureNotice;
import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Inset;
import com.dreadedzombie.lensbridge.Stealth;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stealth capture: don't copy capture frames to the window. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    private void lensbridge$beforeFrame(boolean advanceGameTime, CallbackInfo ci) {
        float partialTick = ((Minecraft) (Object) this).getDeltaTracker().getGameTimeDeltaPartialTick(false);
        DirectorCamera.beforeCamera(partialTick);
        Inset.beforeFrame(partialTick);
    }

    @Inject(method = "runTick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/GameRenderer;render(Lnet/minecraft/client/DeltaTracker;Z)V"))
    private void lensbridge$afterFrame(boolean advanceGameTime, CallbackInfo ci) {
        float partialTick = ((Minecraft) (Object) this).getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Inset.afterFrame(partialTick);
        Game.onFrame(partialTick);
    }

    @Redirect(method = "runTick", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen()V"))
    private void lensbridge$maybeBlit(RenderTarget target) {
        if (!Stealth.active() || CaptureNotice.covering()) {   // the card, not a held picture
            target.blitToScreen();
        }
    }
}
