package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.tools.ExportClock;
import com.dreadedzombie.lensbridge.tools.StudioEffects;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
    @Inject(method = "extract", at = @At("RETURN"))
    private void lensbridge$effects(ParticlesRenderState state, Frustum frustum, Camera camera,
                                     float partial, CallbackInfo ci) {
        StudioEffects.extract(state,camera);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void lensbridge$particleTick(CallbackInfo ci) {
        ExportClock.particleTick();
    }
}
