package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.InputDriver;
import com.dreadedzombie.lensbridge.UserControls;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces NeoForge's ScreenEvent.Opening: release held keys and let Esc leave a camera mode instead of pausing. */
@Mixin(Gui.class)
public abstract class GuiMixin {
    @Shadow
    public abstract Screen screen();

    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void lensbridge$screenOpening(Screen newScreen, CallbackInfo ci) {
        if (newScreen == null) {
            return;
        }
        InputDriver.onScreenOpening(newScreen);
        if (UserControls.onScreenOpening(newScreen, this.screen())) {
            ci.cancel();
        }
    }
}
