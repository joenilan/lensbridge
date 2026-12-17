package com.dreadedzombie.lensbridge.mixin;

import com.dreadedzombie.lensbridge.UserControls;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While flying the drone with WASD/Space/Shift, the player stays put (was NeoForge's MovementInputUpdateEvent). */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void lensbridge$holdStill(CallbackInfo ci) {
        if (UserControls.piloting()) {
            ClientInput self = (ClientInput) (Object) this;
            self.keyPresses = Input.EMPTY;
            ((ClientInputAccessor) self).lensbridge$setMoveVector(Vec2.ZERO);
        }
    }
}
