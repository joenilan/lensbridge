package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.DirectorCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Director camera: override position/rotation/FOV as the camera is placed, and draw the player as if in 3rd person. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yRot, float xRot);

    @Shadow
    public abstract org.joml.Quaternionf rotation();

    @Inject(method = "setup", at = @At("TAIL"))
    private void lensbridge$director(Level level, Entity entity, boolean detached, boolean mirror, float partialTick,
                                     CallbackInfo ci) {
        if (DirectorCamera.restoringPlayerView) {
            return;   // handing the camera back to the player after a hidden frame: no override
        }
        if (com.dreadedzombie.lensbridge.Inset.thisFrame || com.dreadedzombie.lensbridge.Inset.fullFrame) {
            // a picture-in-picture frame (never shown on screen): the inset camera wins over everything else
            this.setRotation(com.dreadedzombie.lensbridge.Inset.camYaw, com.dreadedzombie.lensbridge.Inset.camPitch);
            this.setPosition(com.dreadedzombie.lensbridge.Inset.camPos);
            com.dreadedzombie.lensbridge.Inset.poseApplied = true;
            return;
        }
        com.dreadedzombie.lensbridge.Inset.normalFrame();
        if (DirectorCamera.shown()) {
            this.setRotation(DirectorCamera.yaw, DirectorCamera.pitch);
            if (DirectorCamera.roll != 0f) {
                this.rotation().rotateZ((float) Math.toRadians(DirectorCamera.roll));
            }
            this.setPosition(DirectorCamera.pos);
            DirectorCamera.appliedThisFrame = true;
        }
    }

    @Inject(method = "isDetached", at = @At("HEAD"), cancellable = true)
    private void lensbridge$detached(CallbackInfoReturnable<Boolean> cir) {
        if (DirectorCamera.restoringPlayerView) {
            return;
        }
        if (DirectorCamera.shown() || com.dreadedzombie.lensbridge.Inset.thisFrame || com.dreadedzombie.lensbridge.Inset.fullFrame) {
            cir.setReturnValue(true);
        }
    }
}
