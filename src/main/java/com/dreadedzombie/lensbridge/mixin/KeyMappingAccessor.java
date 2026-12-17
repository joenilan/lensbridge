package com.dreadedzombie.lensbridge.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets {@code press} click a key mapping by name, and the Alt+key controls read the rebound key. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("key")
    InputConstants.Key lensbridge$getKey();

    @Accessor("clickCount")
    int lensbridge$getClickCount();

    @Accessor("clickCount")
    void lensbridge$setClickCount(int count);
}
