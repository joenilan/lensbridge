package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.tools.ExportClock;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void lensbridge$particleTick(CallbackInfo ci) {
        ExportClock.particleTick();
    }
}
