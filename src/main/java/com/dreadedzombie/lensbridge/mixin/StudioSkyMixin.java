package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.tools.StudioSky;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biome.Precipitation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Render scope covers vanilla extraction and shader uniform reads during rendering. */
@Mixin(GameRenderer.class)
abstract class StudioSkyMixin {
    @WrapMethod(method = "extract")
    private void lensbridge$skyExtract(DeltaTracker delta, boolean tick, Operation<Void> original) {
        StudioSky.render(() -> original.call(delta,tick));
    }

    @WrapMethod(method = "render")
    private void lensbridge$skyRender(Operation<Void> original) {
        StudioSky.render(() -> original.call());
    }
}

@Mixin(EnvironmentAttributeProbe.class)
abstract class SkyProbeMixin {
    @ModifyReturnValue(method = "getValue", at = @At("RETURN"))
    private Object lensbridge$visual(Object original, EnvironmentAttribute<?> key, float partial) {
        var s = StudioSky.current();
        return s == null ? original : s.visual(key,original);
    }
}

@Mixin(Level.class)
abstract class SkyLevelMixin {
    @ModifyReturnValue(method = "getDefaultClockTime", at = @At("RETURN"))
    private long lensbridge$renderClock(long original) {
        var s = StudioSky.current();
        return s != null && (Object)this == s.level ? Math.floorDiv(original,24000L)*24000L+s.sky.day() : original;
    }

    @ModifyReturnValue(method = "getRainLevel", at = @At("RETURN"))
    private float lensbridge$renderRain(float original) {
        var s = StudioSky.current();
        return s != null && (Object)this == s.level ? s.sky.rain() : original;
    }

    @ModifyReturnValue(method = "getThunderLevel", at = @At("RETURN"))
    private float lensbridge$renderThunder(float original) {
        var s = StudioSky.current();
        return s != null && (Object)this == s.level ? 0 : original;
    }
}

@Mixin(WeatherEffectRenderer.class)
abstract class SkyWeatherMixin {
    // On a dry set (including a void world), allow staged rain. Keep snow and roof occlusion.
    @WrapOperation(method = "extractRenderState", at = @At(value="INVOKE",
            target="Lnet/minecraft/client/multiplayer/ClientLevel;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Precipitation lensbridge$precipitation(ClientLevel level, BlockPos pos, Operation<Precipitation> original) {
        var kind = original.call(level,pos);
        var s = StudioSky.current();
        return kind == Precipitation.NONE && s != null && s.sky.rain() > 0 ? Precipitation.RAIN : kind;
    }

    @WrapOperation(method = "extractRenderState", at = @At(value="INVOKE",
            target="Lnet/minecraft/client/multiplayer/ClientLevel;getGameTime()J"))
    private long lensbridge$rainTime(ClientLevel level, Operation<Long> original) {
        var s = StudioSky.current();
        return s == null ? original.call(level) : (long)s.weatherTicks;
    }

    @ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private float lensbridge$rainPartial(float original) {
        var s = StudioSky.current();
        return s == null ? original : (float)(s.weatherTicks % 1);
    }
}

@Mixin(LightmapRenderStateExtractor.class)
abstract class SkyLightMixin {
    @Shadow private boolean needsUpdate;
    @Unique private boolean lensbridge$restoreLight;

    // Even on a frozen tick, refresh once more after the capture so the next frame uses normal light.
    @Inject(method="extract", at=@At("HEAD"))
    private void lensbridge$skyLight(CallbackInfo ci) {
        boolean active = StudioSky.current() != null;
        if (active || lensbridge$restoreLight) needsUpdate = true;
        lensbridge$restoreLight = active;
    }
}

@Mixin(AtmosphericFogEnvironment.class)
abstract class SkyFogMixin {
    @Inject(method="setupFog", at=@At("RETURN"))
    private void lensbridge$mist(FogData data, net.minecraft.client.Camera camera, ClientLevel level,
                                  float partial, DeltaTracker delta, CallbackInfo ci) {
        var s = StudioSky.current();
        if (s == null || s.sky.fog() == 0) return;
        float density = s.sky.fog();
        float end = 18 / density;
        data.environmentalStart = Math.min(data.environmentalStart, end*(1-density)*.28f);
        data.environmentalEnd = Math.min(data.environmentalEnd, end);
        data.skyEnd = Math.min(data.skyEnd, end);
        data.cloudEnd = Math.min(data.cloudEnd, end);
    }
}
