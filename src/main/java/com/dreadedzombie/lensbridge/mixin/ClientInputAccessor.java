package com.dreadedzombie.lensbridge.mixin;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets KeyboardInputMixin clear the player's move vector while drone piloting. */
@Mixin(ClientInput.class)
public interface ClientInputAccessor {
    @Accessor("moveVector")
    void lensbridge$setMoveVector(Vec2 vector);
}
