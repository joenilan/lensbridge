package com.dreadedzombie.lensbridge.fabric;

import com.dreadedzombie.lensbridge.server.LensbridgeServer;
import net.fabricmc.api.ModInitializer;

/** Main entrypoint (both sides): the optional server side. The client side is LensbridgeFabricClient. */
public final class LensbridgeFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        LensbridgeServer.init();
    }
}
