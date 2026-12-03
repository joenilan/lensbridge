package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.Inset;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.x: renderItemInHand still asks CameraType.isFirstPerson() (through the options render state), so the same hook applies.
 * No first-person hand over a frame that isn't the person's own view: full-view watching (another camera), and captures
 * asked to leave the player out ({@code hide_player}).
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private GuiRenderer guiRenderer;

    /**
     * What the player sees while an AI works (CaptureNotice): after the frame's own GUI pass, keep a clean copy of the
     * frame for captures, then draw the overlay over the window's picture in a second GUI pass. 26.x: the GUI state is
     * extracted before render() and reset by GuiRenderer.render(), so the second pass extracts into the now empty
     * state and renders it again, before the GUI renderer's endFrame and before Minecraft blits to the window surface.
     */
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/render/GuiRenderer;endFrame()V"))
    private void lensbridge$captureNotice(CallbackInfo ci) {
        com.dreadedzombie.lensbridge.CaptureNotice.afterFrame(this.minecraft, draw -> {
            net.minecraft.client.renderer.state.gui.GuiRenderState state =
                    ((GameRenderer) (Object) this).gameRenderState().guiRenderState;
            state.reset();
            draw.accept(new GuiGraphicsExtractor(this.minecraft, state, -1, -1));
            this.guiRenderer.render();
        });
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
