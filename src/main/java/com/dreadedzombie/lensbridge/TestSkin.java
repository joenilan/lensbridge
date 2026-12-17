package com.dreadedzombie.lensbridge;

import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * A test skin for the local player (tool {@code test_skin}): a dark chequer on the base layer and a bright,
 * fully opaque chequer on every outer layer (hat, jacket, sleeves, trouser layers). Normal skins leave the outer
 * layers mostly see-through, which hides a worn model that clips into them; with this skin any clipping or flicker
 * shows at once. Only drawn on this computer; nothing is sent to the server.
 *
 * <p>26.4 removed DynamicTexture and TextureManager.register, so the deterministic 64x64 skin lives as a static
 * resource ({@code assets/lensbridge/textures/test_skin.png}) instead of being generated at runtime.
 */
public final class TestSkin {
    private static final Identifier ID = Identifier.fromNamespaceAndPath("lensbridge", "test_skin");
    private static volatile boolean on;
    private static final PlayerSkin SKIN = new PlayerSkin(
            new ClientAsset.ResourceTexture(ID), null, null, PlayerModelType.WIDE, true);

    private TestSkin() {
    }

    public static boolean on() {
        return on;
    }

    /** Render thread. */
    public static void set(boolean wear) {
        on = wear;
    }

    /** The skin to draw for the local player while the test skin is on, else null. */
    public static PlayerSkin skin() {
        return on ? SKIN : null;
    }
}
