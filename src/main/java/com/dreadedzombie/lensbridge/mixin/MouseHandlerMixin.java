package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.UserControls;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces NeoForge's InputEvent.MouseScrollingEvent: mouse wheel zooms while editing a tripod. */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void lensbridge$scroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
        if (Minecraft.getInstance().gui.screen() == null && UserControls.onScroll(yOffset)) {
            ci.cancel();
        }
    }
}
