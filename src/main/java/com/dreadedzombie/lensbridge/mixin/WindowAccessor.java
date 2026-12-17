package com.dreadedzombie.lensbridge.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 26.4 Window.isWindowFullscreen() is private; Lensbridge remembers whether the window was fullscreen to restore it. */
@Mixin(Window.class)
public interface WindowAccessor {
    @Accessor("fullscreen")
    boolean lensbridge$isFullscreen();
}
