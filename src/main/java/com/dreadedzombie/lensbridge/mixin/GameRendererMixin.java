package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Inset;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.At;

/**
 * No first-person hand over a frame that isn't the person's own view: full-view watching (another camera), and captures
 * asked to leave the player out ({@code hide_player}).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow @Final net.minecraft.client.gui.render.state.GuiRenderState guiRenderState;
    @Shadow @Final private net.minecraft.client.gui.render.GuiRenderer guiRenderer;
    @Shadow @Final private net.minecraft.client.renderer.fog.FogRenderer fogRenderer;
    @Shadow @Final private net.minecraft.client.Minecraft minecraft;

    /**
     * The "Lensbridge is filming, don't touch" card (CaptureNotice): after the frame's own GUI pass, keep a clean copy of
     * the frame for captures, then draw the card over the window's picture in a second GUI pass.
     */
    @Inject(method = "render", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;incrementFrameNumber()V"))
    private void lensbridge$captureNotice(net.minecraft.client.DeltaTracker deltaTracker, boolean renderLevel, CallbackInfo ci) {
        com.dreadedzombie.lensbridge.CaptureNotice.afterFrame(this.minecraft, draw -> {
            this.guiRenderState.reset();
            net.minecraft.client.gui.GuiGraphics g = new net.minecraft.client.gui.GuiGraphics(this.minecraft, this.guiRenderState, -1, -1);
            draw.accept(g);
            this.guiRenderer.render(this.fogRenderer.getBuffer(net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE));
        });
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void lensbridge$directorFov(Camera camera, float partialTick, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        if (!DirectorCamera.restoringPlayerView && !Inset.thisFrame && !Inset.fullFrame
                && DirectorCamera.shown() && DirectorCamera.fov > 0) {
            cir.setReturnValue(DirectorCamera.fov);
        }
    }

    @WrapOperation(method = "renderItemInHand", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
    private boolean lensbridge$noHandInFullView(CameraType type, Operation<Boolean> original) {
        // nor while the window shows an AI's camera (CaptureNotice): the hand would float over someone else's view
        return !Inset.fullFrame && !com.dreadedzombie.lensbridge.Capture.hidingPlayer()
                && !(com.dreadedzombie.lensbridge.DirectorCamera.shown() && !com.dreadedzombie.lensbridge.DirectorCamera.onScreen())
                && original.call(type);
    }
}
