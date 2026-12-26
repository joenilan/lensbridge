package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.cinema.Effects;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Append transient geometry to this view only. Vanilla handles depth and translucency. */
public final class StudioEffects {
    private static final Identifier[] MASKS=java.util.Arrays.stream(Effects.Kind.values())
            .map(k->Identifier.fromNamespaceAndPath("lensbridge","studio_"+k.name().toLowerCase(Locale.ROOT)))
            .toArray(Identifier[]::new);

    public static void extract(ParticlesRenderState particles,Camera camera) {
        var scope=StudioSky.effectsScope();
        if (scope==null) return;
        var atlas=Game.mc().getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES);
        var batch=new QuadParticleRenderState();
        var eye=camera.position();
        var axis=new Vector3f(-.36f,1,.16f).normalize();
        var tilt=new Quaternionf();
        scope.sampleEffects((kind,x,y,z,size,alpha,rgb)->{
            float dx=(float)(x-eye.x),dy=(float)(y-eye.y),dz=(float)(z-eye.z);
            float distance=dx*dx+dy*dy+dz*dz;
            if (distance<.04 || distance>128*128 || alpha<.1) return;
            var mask=atlas.getSprite(MASKS[kind.ordinal()]);
            if (mask==atlas.missingSprite()) return;
            var q=camera.rotation();
            if (kind==Effects.Kind.SHAFTS || kind==Effects.Kind.MIST) {
                // Keep wisps horizontal and shafts aligned to a fixed world axis, even during a roll.
                var up=kind==Effects.Kind.SHAFTS ? axis : new Vector3f(0,1,0);
                var right=new Vector3f(dx,dy,dz).cross(up);
                if (right.lengthSquared()<1e-5) return;
                right.normalize();
                var normal=right.cross(up,new Vector3f());
                q=tilt.setFromNormalized(new org.joml.Matrix3f(right,up,normal));
            }
            batch.add(SingleQuadParticle.Layer.TRANSLUCENT,dx,dy,dz,q.x,q.y,q.z,q.w,(float)size,
                    mask.getU0(),mask.getU1(),mask.getV0(),mask.getV1(),((int)Math.round(255*alpha)<<24)|rgb,0xf000f0);
        });
        if (!batch.isEmpty()) particles.add(batch);
    }
}
