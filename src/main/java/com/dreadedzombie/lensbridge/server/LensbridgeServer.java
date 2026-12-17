package com.dreadedzombie.lensbridge.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The optional server side of Lensbridge. Lensbridge is a client mod, but a server owner can also install it to set
 * the rules for their server: who may use free cameras (drone, tripod views, director shots) and who may let an AI
 * assistant act for them (move, look, press keys, click menus, chat, run commands). Without it, clients use their
 * built-in rule: ops and spectators only, anything goes in singleplayer.
 *
 * <p>Fabric edition: the same {@code config/lensbridge-server.toml} keys are read with a small self-contained reader
 * (Fabric has no ModConfigSpec), and permission modifications go through fabric-permissions-api when a permission mod
 * such as LuckPerms is installed. The Fabric port does not have NeoForge's world-level synced config override yet.
 * Players without Lensbridge can still join: the channel is optional.
 */
public final class LensbridgeServer {
    public static final String MODID = "lensbridge";
    private static final Logger LOGGER = LoggerFactory.getLogger("Lensbridge");
    private static boolean initialized;

    public enum Who { OPS, EVERYONE, NOBODY }

    public static volatile Who CAMERAS = Who.OPS;
    public static volatile Who CONTROL = Who.OPS;
    public static volatile Who SERVER_AGENT = Who.OPS;
    public enum Level { READ, MODERATE, ADMIN }
    public static volatile Level SERVER_AGENT_LEVEL = Level.READ;

    /** Last rule sent to each player, so changes (op/deop, gamemode, permission edits) are pushed within seconds. */
    private static final Map<UUID, Integer> SENT = new HashMap<>();

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        loadConfig();
        PayloadTypeRegistry.clientboundPlay().register(PolicyPayload.TYPE, PolicyPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(AgentDown.TYPE, AgentDown.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AgentUp.TYPE, AgentUp.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(AgentUp.TYPE, (payload, ctx) -> AgentRelay.onCall(payload, ctx));

        ServerLifecycleEvents.SERVER_STARTING.register(AgentRelay::setServer);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> AgentRelay.clearServer());

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer p = handler.player;
            if (p == null) {
                return;
            }
            SENT.remove(p.getUUID());
            send(p);
            AgentRelay.forget(p.getUUID());
            AgentRelay.sync(p);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer p = handler.player;
            if (p == null) {
                return;
            }
            SENT.remove(p.getUUID());
            AgentRelay.forget(p.getUUID());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 40 == 0) {
                server.getPlayerList().getPlayers().forEach(p -> {
                    send(p);
                    AgentRelay.sync(p);
                });
            }
        });
        if (FabricLoader.getInstance().isModLoaded("agentlink")) {
            // Agentlink is NeoForge-only and its InterModComms contract has no Fabric counterpart yet.
            LOGGER.info("Lensbridge: Agentlink is installed but server-tool relay setup over InterModComms is not available on Fabric yet");
        }
    }

    // ------------------------------------------------------------------ config (config/lensbridge-server.toml)

    private static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("lensbridge-server.toml");
        Map<String, String> raw = new HashMap<>();
        boolean exists = Files.exists(file);
        if (exists) {
            try {
                parse(Files.readAllLines(file, StandardCharsets.UTF_8), raw);
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Lensbridge: could not read {}, using defaults: {}", file, e.toString());
            }
        }
        boolean rewrite = !exists;
        Who cams = enumOr(Who.class, raw.get("freeCameras"), Who.OPS);
        if (cams == null) {
            rewrite = true;
            cams = Who.OPS;
        }
        Who ctrl = enumOr(Who.class, raw.get("aiControl"), Who.OPS);
        if (ctrl == null) {
            rewrite = true;
            ctrl = Who.OPS;
        }
        Who agent = enumOr(Who.class, raw.get("serverAgent"), Who.OPS);
        if (agent == null) {
            rewrite = true;
            agent = Who.OPS;
        }
        Level level = enumOr(Level.class, raw.get("serverAgentLevel"), Level.READ);
        if (level == null) {
            rewrite = true;
            level = Level.READ;
        }
        CAMERAS = cams;
        CONTROL = ctrl;
        SERVER_AGENT = agent;
        SERVER_AGENT_LEVEL = level;
        if (rewrite) {
            writeConfig(file);
        }
    }

    private static <E extends Enum<E>> E enumOr(Class<E> type, String text, E fallback) {
        if (text == null) {
            return fallback;
        }
        String v = text.trim();
        if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
            v = v.substring(1, v.length() - 1);
        }
        try {
            return Enum.valueOf(type, v.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The subset of TOML this file uses: {@code key = "VALUE"} lines and # comments. */
    private static void parse(java.util.List<String> lines, Map<String, String> out) {
        for (String line : lines) {
            String s = stripComment(line).strip();
            if (s.isEmpty()) {
                continue;
            }
            if (s.startsWith("[") && s.endsWith("]")) {
                continue;   // root keys only; tolerate a section header from a hand-edited file
            }
            int eq = s.indexOf('=');
            if (eq > 0) {
                out.put(s.substring(0, eq).strip(), s.substring(eq + 1).strip());
            }
        }
    }

    private static String stripComment(String line) {
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (c == '#' && !quoted) {
                return line.substring(0, i);
            }
        }
        return line;
    }

    private static void writeConfig(Path file) {
        String text = """
                # Who may use Lensbridge's free cameras here: OPS, EVERYONE or NOBODY.
                # A permission mod can override this per player with the node lensbridge.free_cameras.
                freeCameras = "%s"

                # Who may let an AI assistant act for them through Lensbridge here: OPS, EVERYONE or NOBODY.
                # Permission node: lensbridge.ai_control.
                aiControl = "%s"

                # Who may use this server's tools from their own AI assistant (needs Agentlink on the server).
                # Permission node: lensbridge.server_agent (read / moderate / admin as boolean suffix nodes).
                serverAgent = "%s"
                serverAgentLevel = "%s"
                """.formatted(CAMERAS.name(), CONTROL.name(), SERVER_AGENT.name(), SERVER_AGENT_LEVEL.name());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Lensbridge: could not write {}: {}", file, e.toString());
        }
    }

    // ------------------------------------------------------------------ rules and permission nodes

    static boolean allowed(Who who, ServerPlayer player, boolean spectatorsToo) {
        return switch (who) {
            case EVERYONE -> true;
            case NOBODY -> false;
            case OPS -> player != null && (player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
                    || (spectatorsToo && player.isSpectator()));
        };
    }

    static boolean camerasPermission(ServerPlayer p) {
        return Permissions.check(p, MODID + ".free_cameras", allowed(CAMERAS, p, true));
    }

    static boolean controlPermission(ServerPlayer p) {
        return Permissions.check(p, MODID + ".ai_control", allowed(CONTROL, p, false));
    }

    /** The player's server-tools access ("none" / "read" / "moderate" / "admin"), server side only. */
    public static String agentAccess(ServerPlayer p) {
        boolean base = allowed(SERVER_AGENT, p, false);
        String def = base ? SERVER_AGENT_LEVEL.name().toLowerCase(Locale.ROOT) : "none";
        // fabric-permissions-api has boolean nodes; check the level suffixes first so a permission mod can lower or
        // raise the configured default per player.
        if (Permissions.check(p, MODID + ".server_agent.admin", false)) {
            return "admin";
        }
        if (Permissions.check(p, MODID + ".server_agent.moderate", false)) {
            return "moderate";
        }
        if (Permissions.check(p, MODID + ".server_agent.read", false)) {
            return "read";
        }
        return def;
    }

    private static void send(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, PolicyPayload.TYPE)) {
            return;   // the player doesn't have Lensbridge
        }
        boolean cams = camerasPermission(p);
        boolean ctrl = controlPermission(p);
        int code = (cams ? 1 : 0) | (ctrl ? 2 : 0);
        Integer before = SENT.put(p.getUUID(), code);
        if (before == null || before != code) {
            ServerPlayNetworking.send(p, new PolicyPayload(cams, ctrl));
        }
    }
}
