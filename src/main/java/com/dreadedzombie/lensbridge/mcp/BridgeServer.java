package com.dreadedzombie.lensbridge.mcp;

import com.dreadedzombie.lensbridge.BridgeConfig;
import com.dreadedzombie.lensbridge.Lensbridge;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

/**
 * Local HTTP server speaking MCP "Streamable HTTP" (JSON-RPC 2.0, plain JSON responses) on /mcp, plus a
 * simple REST mirror for scripts: POST /api/&lt;tool&gt; with the arguments as the JSON body.
 * Every request needs {@code Authorization: Bearer <token>} except GET /health.
 */
public final class BridgeServer {
    private static final Gson GSON = new Gson();
    private static final String PROTOCOL = "2025-06-18";
    private final Map<String, Tool> tools = new LinkedHashMap<>();
    private final BridgeConfig config;
    private HttpServer http;

    public BridgeServer(BridgeConfig config) {
        this.config = config;
    }

    public void register(Tool tool) {
        if (CAPTURES.contains(tool.name()) && tool.schema().has("properties")) {
            JsonObject p = new JsonObject();
            p.addProperty("type", "boolean");
            p.addProperty("description", "Leave your own character out of the picture: model, held items, armour, cape, "
                    + "name tag, shadow and first-person hand. Shown again when the capture ends, even if it fails. "
                    + "Default: the config's hidePlayerInCaptures (false).");
            tool.schema().getAsJsonObject("properties").add("hide_player", p);
        }
        this.tools.put(tool.name(), tool);
    }

    public Map<String, Tool> tools() {
        return this.tools;
    }

    public void start() throws IOException {
        this.http = HttpServer.create(new InetSocketAddress(this.config.host, this.config.port), 0);
        try {
            if (!java.net.InetAddress.getByName(this.config.host).isLoopbackAddress()) {
                Lensbridge.LOGGER.warn("Lensbridge: \"host\" is {} - not this computer only. Anyone on that network who learns the "
                        + "token can see and drive this game; traffic is not encrypted. Use 127.0.0.1 unless you mean it.", this.config.host);
            }
        } catch (java.net.UnknownHostException e) {
            // HttpServer.create has already accepted the address
        }
        this.http.setExecutor(Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "lensbridge-http");
            t.setDaemon(true);
            return t;
        }));
        this.http.createContext("/health", ex -> send(ex, 200, "{\"ok\":true,\"name\":\"lensbridge\"}"));
        this.http.createContext("/mcp", this::handleMcp);
        this.http.createContext("/api/", this::handleRest);
        this.http.createContext("/ui", BridgeServer::handleUi);
        this.http.createContext("/docs", BridgeServer::handleDocs);
        this.http.createContext("/file", this::handleFile);
        this.http.start();
        Lensbridge.LOGGER.info("Lensbridge listening on http://{}:{}/mcp ({} tools)", this.config.host, this.config.port, this.tools.size());
    }

    public void stop() {
        if (this.http != null) {
            this.http.stop(0);
        }
    }

    /** Bundled guides by short name (no token: they are public docs, and only served on this machine). */
    public static final java.util.Map<String, String> DOCS = java.util.Map.of(
            "user-guide", "USER_GUIDE.md", "agent-guide", "AGENT_GUIDE.md", "tools", "TOOLS.md", "readme", "README.md");

    public static String doc(String name) {
        String file = DOCS.get(name);
        if (file == null) {
            return null;
        }
        try (var in = BridgeServer.class.getResourceAsStream("/assets/lensbridge/docs/" + file)) {
            return in == null ? null : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    /** /docs (index) and /docs/<name>: the bundled guides, as readable pages. */
    static void handleDocs(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String name = path.length() > 6 ? path.substring(6) : "";
        String md = name.isEmpty() ? null : doc(name);
        StringBuilder html = new StringBuilder("<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>"
                + "<title>Lensbridge docs</title><style>body{background:#111318;color:#e6e6ea;font:15px/1.55 system-ui,sans-serif;"
                + "max-width:900px;margin:24px auto;padding:0 16px}a{color:#f5c542}pre{white-space:pre-wrap;font:14px/1.55 ui-monospace,"
                + "monospace;background:#181b22;padding:16px;border:1px solid #2a2e38;border-radius:6px}</style>"
                + "<p><a href='/docs/user-guide'>User guide</a> · <a href='/docs/agent-guide'>Agent guide</a> · "
                + "<a href='/docs/tools'>Tool reference</a> · <a href='/docs/readme'>README</a></p>");
        if (md == null) {
            html.append("<h1>Lensbridge docs</h1><p>Pick a guide above.</p>");
        } else {
            html.append("<pre>").append(md.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")).append("</pre>");
        }
        byte[] page = html.toString().getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
        ex.sendResponseHeaders(md == null && !name.isEmpty() ? 404 : 200, page.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(page);
        }
        ex.close();
    }

    static void handleUi(HttpExchange ex) throws IOException {
        try (var in = BridgeServer.class.getResourceAsStream("/assets/lensbridge/ui/index.html")) {
            byte[] page = in == null ? "missing ui".getBytes(StandardCharsets.UTF_8) : in.readAllBytes();
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, page.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(page);
            }
        }
        ex.close();
    }

    /** Serve a file from the capture folder (thumbnails, screenshots, videos). Token via header or ?token=. */
    private void handleFile(HttpExchange ex) throws IOException {
        if (!authorized(ex, true)) {
            send(ex, 401, "{\"error\":\"unauthorized\"}");
            return;
        }
        serveFile(ex);
    }

    /** The /file body, without the token check (Agentlink checks the token before calling it). */
    static void serveFile(HttpExchange ex) throws IOException {
        String q = ex.getRequestURI().getRawQuery() == null ? "" : ex.getRequestURI().getRawQuery();
        String rel = "";
        for (String part : q.split("&")) {
            if (part.startsWith("path=")) {
                rel = java.net.URLDecoder.decode(part.substring(5), StandardCharsets.UTF_8);
            }
        }
        java.nio.file.Path root = com.dreadedzombie.lensbridge.Capture.dir("").toAbsolutePath().normalize();
        java.nio.file.Path file = root.resolve(rel).normalize();
        if (!file.startsWith(root) || !java.nio.file.Files.isRegularFile(file)) {
            send(ex, 404, "{\"error\":\"not found\"}");
            return;
        }
        String name = file.getFileName().toString();
        ex.getResponseHeaders().set("Content-Type", name.endsWith(".png") ? "image/png" : name.endsWith(".mp4") ? "video/mp4"
                : name.endsWith(".gif") ? "image/gif" : "application/octet-stream");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, java.nio.file.Files.size(file));
        try (OutputStream out = ex.getResponseBody()) {
            java.nio.file.Files.copy(file, out);
        }
        ex.close();
    }

    /**
     * {@code queryToken}: also accept ?token=. Only /file does (an <img> or <video> tag can't send a header); everywhere
     * else the token must be in the Authorization header, so it doesn't end up in URLs, logs and browser history.
     */
    private boolean authorized(HttpExchange ex, boolean queryToken) {
        String header = ex.getRequestHeaders().getFirst("Authorization");
        String q = ex.getRequestURI().getRawQuery();
        if (queryToken && header == null && q != null) {
            for (String part : q.split("&")) {
                if (part.startsWith("token=")) {
                    header = "Bearer " + part.substring(6);
                }
            }
        }
        String expected = "Bearer " + this.config.token;
        return header != null && MessageDigest.isEqual(header.getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8));
    }

    private void handleRest(HttpExchange ex) throws IOException {
        if (!authorized(ex, false)) {
            send(ex, 401, "{\"error\":\"unauthorized\"}");
            return;
        }
        String name = ex.getRequestURI().getPath().substring("/api/".length());
        if (name.isEmpty()) {
            JsonArray list = new JsonArray();
            this.tools.values().forEach(t -> list.add(describe(t)));
            send(ex, 200, GSON.toJson(list));
            return;
        }
        Tool tool = this.tools.get(name);
        if (tool == null) {
            send(ex, 404, "{\"error\":\"no such tool: " + name + "\"}");
            return;
        }
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        JsonObject args;
        try {
            args = body.isBlank() ? new JsonObject() : JsonParser.parseString(body).getAsJsonObject();
        } catch (RuntimeException e) {
            // an answer instead of a dropped connection, so the caller can see what was wrong
            JsonObject err = new JsonObject();
            err.addProperty("error", "The request body must be a JSON object with the tool's arguments: " + e.getMessage());
            send(ex, 400, GSON.toJson(err));
            return;
        }
        send(ex, 200, GSON.toJson(call(tool, args).toJson()));
    }

    private void handleMcp(HttpExchange ex) throws IOException {
        if (!authorized(ex, false)) {
            send(ex, 401, "{\"error\":\"unauthorized\"}");
            return;
        }
        if (!"POST".equals(ex.getRequestMethod())) {
            ex.getResponseHeaders().add("Allow", "POST");
            send(ex, 405, "");
            return;
        }
        JsonElement parsed;
        try {
            parsed = JsonParser.parseString(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            send(ex, 400, rpcError(null, -32700, "Parse error"));
            return;
        }
        if (!parsed.isJsonObject() && !parsed.isJsonArray()) {
            send(ex, 400, rpcError(null, -32600, "Invalid request: expected a JSON-RPC object or a batch"));
            return;
        }
        if (parsed.isJsonArray()) {
            JsonArray out = new JsonArray();
            for (JsonElement el : parsed.getAsJsonArray()) {
                if (!el.isJsonObject()) {
                    send(ex, 400, rpcError(null, -32600, "Invalid request: every batch entry must be a JSON-RPC object"));
                    return;
                }
                JsonObject res = rpc(el.getAsJsonObject(), ex);
                if (res != null) {
                    out.add(res);
                }
            }
            if (out.isEmpty()) {
                send(ex, 202, "");
            } else {
                send(ex, 200, GSON.toJson(out));
            }
            return;
        }
        JsonObject res = rpc(parsed.getAsJsonObject(), ex);
        if (res == null) {
            send(ex, 202, "");
        } else {
            send(ex, 200, GSON.toJson(res));
        }
    }

    /** Handle one JSON-RPC message; null for notifications. */
    private JsonObject rpc(JsonObject msg, HttpExchange ex) {
        JsonElement id = msg.get("id");
        String method = msg.has("method") && msg.get("method").isJsonPrimitive() ? msg.get("method").getAsString() : "";
        JsonObject params = msg.has("params") && msg.get("params").isJsonObject() ? msg.getAsJsonObject("params") : new JsonObject();
        if (id == null) {
            return null;   // notification (e.g. notifications/initialized)
        }
        switch (method) {
            case "initialize" -> {
                JsonObject result = new JsonObject();
                result.addProperty("protocolVersion", params.has("protocolVersion") ? params.get("protocolVersion").getAsString() : PROTOCOL);
                JsonObject caps = new JsonObject();
                caps.add("tools", new JsonObject());
                result.add("capabilities", caps);
                JsonObject info = new JsonObject();
                info.addProperty("name", "lensbridge");
                info.addProperty("version", Lensbridge.VERSION);
                result.add("serverInfo", info);
                result.addProperty("instructions", INSTRUCTIONS);
                ex.getResponseHeaders().add("Mcp-Session-Id", UUID.randomUUID().toString());
                return rpcResult(id, result);
            }
            case "ping" -> {
                return rpcResult(id, new JsonObject());
            }
            case "tools/list" -> {
                JsonArray list = new JsonArray();
                this.tools.values().forEach(t -> list.add(describe(t)));
                JsonObject result = new JsonObject();
                result.add("tools", list);
                return rpcResult(id, result);
            }
            case "tools/call" -> {
                String name = params.has("name") && params.get("name").isJsonPrimitive() ? params.get("name").getAsString() : "";
                Tool tool = this.tools.get(name);
                if (tool == null) {
                    return GSON.fromJson(rpcError(id, -32602, "Unknown tool: " + name), JsonObject.class);
                }
                JsonObject args = params.has("arguments") && params.get("arguments").isJsonObject()
                        ? params.getAsJsonObject("arguments") : new JsonObject();
                return rpcResult(id, call(tool, args).toJson());
            }
            default -> {
                return GSON.fromJson(rpcError(id, -32601, "Method not found: " + method), JsonObject.class);
            }
        }
    }

    /**
     * Tools that act as the player: a bot, as far as a server is concerned (see Policy). That includes the ones that
     * send commands for a shoot (scene, multicam, the Showcase Stage); frame-exact captures with world=sync / frozen /
     * step send /tick commands too and are checked where the mode is known (Rendering.render). Not `restore`: it only
     * undoes what an allowed `scene` did, and must always be able to put the window and shaders back.
     */
    private static final java.util.Set<String> CONTROL = java.util.Set.of("command", "chat", "look", "hold_keys", "press",
            "hotbar", "screen_click", "screen_scroll", "close_screen",
            "scene", "multicam", "stage_build", "stage_shoot", "stage_clear");

    /** Tools that only look: they don't change the "Working: ..." line of the player's banner. */
    private static final java.util.Set<String> PASSIVE = java.util.Set.of("status", "chat_log", "wait", "find_entities",
            "inspect", "list_captures", "screen_info", "guide", "agent_inbox", "path_list", "path_get");

    /** Run a tool the way every transport does: server rules first, errors become an error result. */
    public static Tool.Result call(Tool tool, JsonObject args) {
        Boolean hidePlayer = args.has("hide_player") && args.get("hide_player").isJsonPrimitive()
                ? args.get("hide_player").getAsBoolean() : null;
        com.dreadedzombie.lensbridge.Capture.HIDE_PLAYER_REQUEST.set(hidePlayer);
        if (!PASSIVE.contains(tool.name())) {
            com.dreadedzombie.lensbridge.CaptureNotice.task = tool.name();
        }
        com.dreadedzombie.lensbridge.CaptureNotice.callStarted(tool.name());
        try {
            if (CONTROL.contains(tool.name())) {
                com.dreadedzombie.lensbridge.Policy.requireControl(tool.name());
            }
            return tool.handler().apply(new Tool.Args(args));
        } catch (RuntimeException e) {
            Lensbridge.LOGGER.debug("Lensbridge tool {} failed", tool.name(), e);
            return Tool.Result.error(tool.name() + " failed: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        } finally {
            com.dreadedzombie.lensbridge.CaptureNotice.callEnded();
            com.dreadedzombie.lensbridge.Capture.HIDE_PLAYER_REQUEST.remove();
        }
    }

    /** Tools that capture pictures or video: they take hide_player. */
    private static final java.util.Set<String> CAPTURES = java.util.Set.of("director", "screenshot", "record", "capture_orbit",
            "capture_path", "capture_program", "stage_shoot", "tripod_shots", "tripod_thumbs", "multicam", "shotlist_run");

    private static JsonObject describe(Tool t) {
        JsonObject o = new JsonObject();
        o.addProperty("name", t.name());
        o.addProperty("description", t.description());
        o.add("inputSchema", t.schema());
        return o;
    }

    private static JsonObject rpcResult(JsonElement id, JsonObject result) {
        JsonObject o = new JsonObject();
        o.addProperty("jsonrpc", "2.0");
        o.add("id", id);
        o.add("result", result);
        return o;
    }

    private static String rpcError(JsonElement id, int code, String message) {
        JsonObject err = new JsonObject();
        err.addProperty("code", code);
        err.addProperty("message", message);
        JsonObject o = new JsonObject();
        o.addProperty("jsonrpc", "2.0");
        o.add("id", id);
        o.add("error", err);
        return GSON.toJson(o);
    }

    private static void send(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        if (status == 202 || bytes.length == 0) {
            ex.sendResponseHeaders(status, -1);
        } else {
            ex.sendResponseHeaders(status, bytes.length);
            try (OutputStream out = ex.getResponseBody()) {
                out.write(bytes);
            }
        }
        ex.close();
    }

    static final String INSTRUCTIONS = """
            Lensbridge drives a LIVE Minecraft client that a person may be playing. Read the full agent guide first: call the \
            `guide` tool (or guide {"name":"tools"} for the tool reference).
            Rules: (1) Start with `status`. (2) NEVER use the player's own view as your camera - frame with camera_look_at, \
            tripods (tripod_place/tripod_ring) or drone_fly; with stealth capture the player's screen doesn't change. You may \
            teleport the player near a location only so its chunks load (ask if they are playing). (3) Never build scenes block \
            by block - use one datapack function / fill. (4) scene {"freeze":true} before staging and shooting; scene \
            {"look":"qa"} for honest lighting (shaders off); `restore` puts the freeze, gamerule, shaders and window back. (5) Flat things (wings, items lying down) need ~45-60 degree \
            top-down angles; distance grows with subject size - check tripod_thumbs before tripod_shots. (6) Video speed is \
            true by default: record = real time, capture_* render frame-exact with world=sync; timelapse only via \
            timelapse_interval or world=free. (7) Open and look at the saved images before claiming anything; report \
            honestly and give the person the file paths. (8) Finish with exit_camera (the player is back on their own view, \
            hidden camera released) and restore (undoes scene / window_size changes). (9) The player can ask you from inside the game with /agent <request>: when they want that, \
            LISTEN by calling agent_inbox in a loop (pass each call's next_ack as ack on the next) and answer each request \
            with agent_say (short, in their chat). On a \
            server that lends them its tools, server_tools / server_call reach it. (10) Never send "agentlink confirm" or \
            "agentlink cancel": a person confirms in game.""";

}
