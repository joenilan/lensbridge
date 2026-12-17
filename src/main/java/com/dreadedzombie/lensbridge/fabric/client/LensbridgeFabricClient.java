package com.dreadedzombie.lensbridge.fabric.client;

import com.dreadedzombie.lensbridge.Lensbridge;
import net.fabricmc.api.ClientModInitializer;

/** Client entrypoint: the Lensbridge bridge, cameras, captures and controls. */
public final class LensbridgeFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Lensbridge.init();
    }
}
