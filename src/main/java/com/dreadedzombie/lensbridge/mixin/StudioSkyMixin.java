package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.tools.StudioSky;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.state.WeatherRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.attribute.EnvironmentAttribute;
import net.minecraft.world.attribute.EnvironmentAttributeProbe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome.Precipitation;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In 1.21.11 the world render call owns both extraction and drawing. */
@Mixin(GameRenderer.class)
abstract class StudioSkyMixin {
    @WrapMethod(method = "renderLevel")
    private void lensbridge$skyRender(DeltaTracker delta, Operation<Void> original) {
        StudioSky.render(() -> original.call(delta));
    }
}

@Mixin(EnvironmentAttributeProbe.class)
abstract class SkyProbeMixin {
    @WrapMethod(method = "getValue")
    private Object lensbridge$visual(EnvironmentAttribute<?> key, float partial, Operation<Object> original) {
        var sky = StudioSky.current();
        if (sky != null && (Object)this == Game.mc().gameRenderer.getMainCamera().attributeProbe()) {
            var value = sky.visual(key);
            if (value != null) return value;
        }
        return original.call(key, partial);
    }
}

@Mixin(Level.class)
abstract class SkyLevelMixin {
    @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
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
    @WrapMethod(method = "extractRenderState")
    private void lensbridge$rainTime(Level level, int ticks, float partial, Vec3 camera, WeatherRenderState state,
                                     Operation<Void> original) {
        var sky = StudioSky.current();
        if (sky != null && level == sky.level) {
            ticks = (int)sky.weatherTicks;
            partial = (float)(sky.weatherTicks - ticks);
        }
        original.call(level, ticks, partial, camera, state);
    }

    // On a dry set (including a void world), allow staged rain. Keep snow and roof occlusion.
    @WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/WeatherEffectRenderer;getPrecipitationAt(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Precipitation lensbridge$precipitation(WeatherEffectRenderer renderer, Level level, BlockPos pos,
                                                   Operation<Precipitation> original) {
        var kind = original.call(renderer, level, pos);
        var sky = StudioSky.current();
        if (kind == Precipitation.NONE && sky != null && level == sky.level && sky.sky.rain() > 0
                && level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(pos.getX()),
                        SectionPos.blockToSectionCoord(pos.getZ()))) {
            return Precipitation.RAIN;
        }
        return kind;
    }
}

@Mixin(AtmosphericFogEnvironment.class)
abstract class SkyFogMixin {
    @Inject(method="setupFog", at=@At("RETURN"))
    private void lensbridge$mist(FogData data, Camera camera, ClientLevel level,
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
