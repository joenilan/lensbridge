package com.dreadedzombie.lensbridge;

import com.dreadedzombie.lensbridge.mcp.AgentlinkSupport;
import com.dreadedzombie.lensbridge.mcp.BridgeServer;
import com.dreadedzombie.lensbridge.server.AgentDown;
import com.dreadedzombie.lensbridge.server.PolicyPayload;
import com.dreadedzombie.lensbridge.server.ServerAgent;
import com.dreadedzombie.lensbridge.server.ServerRules;
import com.dreadedzombie.lensbridge.tools.CinemaTools;
import com.dreadedzombie.lensbridge.tools.Tools;
import com.mojang.logging.LogUtils;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

/**
 * Lensbridge: a local bridge that lets AI assistants and scripts see and drive the Minecraft client
 * (MCP over HTTP on 127.0.0.1, token-protected). Client side; the optional server side is LensbridgeServer.
 */
@Environment(EnvType.CLIENT)
public final class Lensbridge {
    public static final String MODID = "lensbridge";
    /** The installed version, from the mod's own metadata (so it can't go stale again). */
    public static final String VERSION = FabricLoader.getInstance().getModContainer(MODID)
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
    public static final Logger LOGGER = LogUtils.getLogger();
    private static BridgeConfig config;
    private static BridgeServer server;

    /** The running bridge (null until started); lets one tool reuse another. */
    public static BridgeServer server() {
        return server;
    }

    public static void init() {
        config = BridgeConfig.load(FabricLoader.getInstance().getConfigDir().resolve("lensbridge.json"));
        // client tick hooks (NeoForge's ClientTickEvent.Pre/Post)
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            InputDriver.onTick();
            PlayerSafety.onTick();
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            UserControls.onTick();
            CinemaTools.onTick();
        });
        // client chat log (NeoForge's ClientChatReceivedEvent)
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, chatType, timestamp) ->
                ChatLog.record(false, message.getString()));
        ClientReceiveMessageEvents.GAME.register((message, overlay) ->
                ChatLog.record(true, message.getString()));
        // leaving the world/server: forget the last server's rules and everything belonging to that world
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            ServerRules.clear();
            ServerAgent.clear();
            UserControls.leaveWorld(true);
        });
        // client commands: /lensbridge and /agent
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            ConnectCommand.register(dispatcher);
            AgentInbox.register(dispatcher);
        });
        // in-game HUD status lines (NeoForge's RenderGuiEvent.Post)
        UserControls.registerKeys();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MODID, "controls"), new HudElement() {
            @Override
            public void extractRenderState(GuiGraphicsExtractor g) {
                UserControls.onHud(g);
            }
        });
        // server -> client payloads (optional: only a server running Lensbridge sends them)
        ClientPlayNetworking.registerGlobalReceiver(PolicyPayload.TYPE, (payload, ctx) -> ctx.client().execute(() -> {
            ServerRules.cameras = payload.cameras();
            ServerRules.control = payload.control();
        }));
        ClientPlayNetworking.registerGlobalReceiver(AgentDown.TYPE, (payload, ctx) ->
                ctx.client().execute(() -> ServerAgent.onDown(payload)));
        if (!config.enabled) {
            LOGGER.info("Lensbridge is disabled in config/lensbridge.json");
            return;
        }
        if (config.keepRunningUnfocused) {
            ClientTickEvents.START_CLIENT_TICK.register(mc -> {
                if (mc.options.pauseOnLostFocus) {
                    mc.options.pauseOnLostFocus = false;
                }
                // don't throttle to AFK frame rates while being driven in the background (only when minimised)
                if (mc.options.inactivityFpsLimit().get() != net.minecraft.client.InactivityFpsLimit.MINIMIZED) {
                    mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
                }
            });
        }
        server = new BridgeServer(config);
        Tools.registerAll(server);
        CinemaTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.DroneTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.ManagerTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.ShowcaseTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.PromoTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.TestTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.ServerAgentTools.registerAll(server);
        com.dreadedzombie.lensbridge.tools.ServerAgentTools.registerInbox(server);
        com.dreadedzombie.lensbridge.tools.ServerAgentTools.registerInset(server);
        if (AgentlinkSupport.installed()) {
            // (Fabric: Agentlink's NeoForge InterModComms contract is not ported yet; see AgentlinkSupport)
            LOGGER.info("Lensbridge: Agentlink is installed but not linked on Fabric yet; starting the built-in server");
        }
        try {
            server.start();
            ClientLifecycleEvents.CLIENT_STOPPING.register(client -> server.stop());
        } catch (Exception e) {
            LOGGER.error("Lensbridge could not start on {}:{}", config.host, config.port, e);
            // remembered, so Alt+C and /lensbridge connect say this instead of pointing at whatever owns the port
            startError = "Lensbridge couldn't start on " + config.host + ":" + config.port + " ("
                    + (e instanceof java.net.BindException ? "the port is already in use by another program or another Minecraft"
                    : e.getMessage()) + "). Change \"port\" in config/lensbridge.json or close the other program, then restart the game.";
        }
    }

    private static volatile String startError;

    /** Why there's nothing for an AI app or the browser to connect to right now, or null when the connection is up. */
    public static String unavailableReason() {
        if (!config.enabled) {
            return "Lensbridge's connection is turned off (\"enabled\": false in config/lensbridge.json).";
        }
        if (AgentlinkSupport.available()) {
            return AgentlinkSupport.linked()
                    && AgentlinkSupport.pageUrl("/ui") != null ? null
                    : "Agentlink carries Lensbridge's connection, but Agentlink isn't listening (see the Agentlink lines in the log).";
        }
        return startError;
    }

    /** The camera manager page, with the token in the fragment: from Agentlink when linked, else the built-in server. */
    public static String managerUrl() {
        String linked = AgentlinkSupport.pageUrl("/ui");
        return linked != null ? linked : "http://" + config.host + ":" + config.port + "/ui#" + config.token;
    }

    public static BridgeConfig config() {
        return config;
    }

    /** Kept for code that only needs the client instance (was a NeoForge @Mod class field). */
    public static Minecraft minecraft() {
        return Minecraft.getInstance();
    }
}
