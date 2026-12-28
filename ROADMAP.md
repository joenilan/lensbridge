# Lensbridge roadmap

Goal: an **in-depth, genuinely useful** film studio and AI bridge for (1) mod testing and (2) promo stills, comparison sheets, Showcase Stages, and video across Minecraft 1.21.11 and 26.3.

## 0.8.1 · Camera equipment

- The single tripod leg extends behind the camera and the two side legs sit toward the lens.
- Both jib rails reach the camera socket. The pivot and counterweight keep their positions.
- Run `python3 tools/check_props.py` to check the models or pass built jar paths to inspect the packaged geometry.

## 0.8.0 release checklist

The original four 0.8.0 builds retain the code and assets tested in dev.14. Only the packaged guides and version metadata changed.

- [x] Run both Java 25 builds, archive and model checks, and deterministic regressions including encoder failure recovery.
- [x] Exercise both directions of Shot and Film Undo, effect placement at the coordinate limits, and draft recovery.
- [x] Load the same packaged jar per loader on 26.4 and 26.4.1. Enter a disposable world, preview and export a combined film, restore the camera and clock, then exit cleanly.
- [x] Verify the patch clients with Sodium, Iris, Dynamic FPS and Complementary. Keep the renderer and limitations in the test report.
- [x] Package and test 26.3 with NeoForge on Java 25.
- [x] Port, package and test 1.21.11 with NeoForge on Java 21.
- [x] Build the original four 0.8.0 jars. Compare contents against the eight dev.14 client runs and verify version ranges, the generated reference and release metadata.
- [x] Build both older Fabric editions and check their final jars in plain and shader clients.
- [x] Start and stop eight dedicated servers with the packaged jars. Verify the class source, list players and save the world before shutdown.
- [x] Prepare the site, wiki, release notes and CurseForge dry runs. Exclude Modrinth while the project is unavailable.
- [x] Confirm release text, site updates and owner approval before publishing. For 26.4.x, use Release on tested Fabric builds and Beta on NeoForge until a matching stable loader is confirmed and tested.

The dated lists below preserve development history. Broader world history, audio mixing, new camera rigs, new creature choreography and letterboxing are follow-up ideas outside this checklist. Reopen feature work only for a concrete regression or an explicit scope change.

### 2026-12-27 · Dedicated server checks

All eight local servers loaded Lensbridge 0.8.0 from the installed jar. Each accepted the list command, saved its disposable world and exited successfully. No players connected. The tests cover startup and shutdown only.

| Minecraft | NeoForge | Fabric Loader 0.20.1 |
|---|---|---|
| 1.21.11 | 21.11.48 | API 0.141.6+1.21.11 |
| 26.3 | 26.3.0.119 | API 0.170.0+26.3 |
| 26.4 | 26.4.0.34-beta | API 0.169.4+26.4 |
| 26.4.1 | 26.4.1.7-beta | API 0.170.0+26.4.1 |

### 2026-12-27 · Fabric 1.21.11 and 26.3

Tested the remapped 1.21.11 jar on Java 21 and the 26.3 jar on Java 25 with Fabric Loader 0.20.1 in private offline worlds on Mesa llvmpipe OpenGL. Both plain clients edited a film, restored a draft, replayed two subjects, exported 40 frames, cancelled a stalled encoder and captured again. Both shader clients exported 12 frames with Complementary Reimagined r5.9.3. All four worlds were removed and the clients exited normally.

| Minecraft | Sodium | Iris | Dynamic FPS |
|---|---|---|---|
| 1.21.11 | 0.8.15 | 1.10.8 | 3.11.6 |
| 26.3 | 0.9.4 | 1.12.3 | 3.11.11 |

No account logins, multiplayer joins, native GPU tests or Vulkan runs. Offline account services were unavailable. On 26.3 the garden datapack reload logged missing vanilla villager trade tags, also seen in the earlier NeoForge run.

## 0.8.0-dev.14 · Stability

- Keep later shared settings when undoing edits across the two panels. Validate effect placement before saving.
- Start replay previews on the requested frame. Bound blocked encoder writes and buffered closes, and observe cancellation while waiting for ffmpeg.

### 2026-12-26 · Packaged client checks

The same jar per loader passed both client checks in private offline worlds on llvmpipe OpenGL. The empty development launchers loaded DirectorTools from each installed jar. All four clients recorded 144 samples per bee over 48 ticks, exported a two-shot replay with no additional world or particle ticks, restored the camera and clock, and shut down cleanly.

| Game | Fabric Loader 0.20.1 | NeoForge | Export |
|---|---|---|---|
| 26.4 | API 0.169.4+26.4 | 26.4.0.34-beta | Plain, 40 frames at 20 fps |
| 26.4.1 | API 0.170.0+26.4.1 | 26.4.1.5-beta | Complementary Reimagined r5.9.3, 12 frames at 12 fps |

Both 26.4 clients also recovered from a blocked encoder in 0.72 seconds and captured again. The 26.4.1 runs used Sodium 0.9.4, Iris 1.12.5 and Dynamic FPS 3.11.11 on Fabric or 3.11.12 on NeoForge. This pass did not cover a physical GPU, Vulkan, a dedicated server or a retail launcher.

### Older NeoForge editions · 2026-12-26

Each edition passed two offline tests of its own packaged jar on llvmpipe OpenGL. The plain test exported 40 frames at 20 fps, then checked cancellation of a stalled encoder and a new capture. The shader test exported 12 frames at 12 fps with Complementary Reimagined r5.9.3. Each test recorded 144 samples per bee over 48 ticks. Replaying the scene for export added zero world and particle ticks. Each test world was deleted before a normal client exit.

| Minecraft | NeoForge | Sodium | Iris | Dynamic FPS | Cancel time |
|---|---|---|---|---|---|
| 26.3 | 26.3.0.102 | 0.9.4 | 1.12.3 | 3.11.11 | 0.72 s |
| 1.21.11 | 21.11.48 | 0.8.14 | 1.10.8 | 3.11.6 | 0.72 s |

For the 1.21.11 Iris test, set `enableB3DValidationLayer = false` in the disposable launcher's `config/neoforge-client.toml` before starting. Iris 1.10.8 failed in `Iris.setDebug` with the development validation wrapper. NeoForge 21.11.48 already defaults to false in production. Leave player profiles unchanged.

## 0.1: done (2026-11-09)

- [x] MCP Streamable HTTP server (JSON-RPC: initialize, tools/list, tools/call, ping) + REST mirror, localhost and token only
- [x] Game-only screenshots with inline previews; frame sequences; ffmpeg MP4/GIF; contact sheets
- [x] Input: hold keys for N ticks, tap, look / look-at, hotbar, chat, commands, close screens
- [x] Inspect: crosshair, nearby entities, hands and hotbar, chat/system log
- [x] Director camera (Camera mixin): free position, yaw/pitch/roll, FOV, player visible
- [x] Promo: `capture_orbit`, `capture_path` (Catmull-Rom, easing, look-at targets), `record` (real time)
- [x] Staging: `scene` (time, weather, freeze/step, lock time), `hud`, `window_size`
- [x] Keeps running unfocused (no pause menu when driven in the background)
- [x] Tested end to end against a live 1.21.11 client: handshake, status, screenshots, director camera, 60-frame orbit → MP4

## 0.2: cinema (done 2026-11-09)

- [x] Targets: entity id / nearest type / point / player, aim offset, smooth partial-tick tracking of moving mobs
- [x] Live camera programs evaluated every frame: **lock**, **orbit** (follows moving targets), **pan** (360°), **rail** (spline; once/loop/pingpong; optional lock), **follow** (chase cam), **dolly zoom**
- [x] `capture_program`: frame-exact rendering of any move at a fixed fps, with optional `tick_step` per frame for perfectly smooth moving subjects in a frozen world
- [x] Named paths: `path_mark` (build interactively from the current view), save / get / list / delete, `path_show` particle preview
- [x] `find_entities`
- [x] Tested live: orbit around a moth, chase cam on a flying wild moth, rail preview, 90-frame rail render → MP4

## 0.3.2: stealth capture, looks, smooth turntables (2026-11-09)

- [x] Step renders interpolate the partial tick per frame (smooth at 60 fps, no 20 Hz judder); multicam too
- [x] `capture_orbit` target + **auto-centre**: shown/hidden probe diff finds the model's real centre and size (largest blob, stable frames, immune to twinkling stars/particles)
- [x] Renders leave the world frozen if it was frozen before

- [x] Stealth capture: director-camera frames render but aren't presented, so the player's screen holds its last frame (no flashing); AI cameras are hidden unless `camera_preview` is on; player hotkeys preview live
- [x] `scene look` presets (qa, noon, golden, sunset, blue_hour, night, dawn, overcast) + Iris shaders on/off (reflection, optional)
- [x] Capture warm-up after idle (fixes stale first frames)
- [x] Stealth batches: `glFinish` on skipped presents (fixes repeated/stale frames in long stealth batches)
- [x] **Camera Manager**: browser panel (M / `/ui`) with thumbnails, groups, enable/disable, field edits, nudges with auto re-render, on-screen preview, save-current-view, delete, shoot enabled; plus the matching AI tools; `/file` serves captures (token, no path escape)
- [x] **Take control** of a camera from the manager (`tripod_edit` / `tripod_edit_finish`): precise drone-style flying, scroll = FOV, Enter saves / Backspace cancels, auto thumbnail refresh; AI `drone_control` sticks take priority over the keyboard while active

## 0.3: drone + tripods (done 2026-11-09)

- [x] Physics drone (`drone_fly`): inertia, accel/speed limits, yaw-rate limit, banking, stabilised gimbal, hover wobble, ground clearance; deterministic under capture_program
- [x] Autonomous modes: hover, mission (waypoints + holds + framing target), orbit, follow (aerial follow-me), dronie, reveal, topdown, fpv; pilot via sticks (`drone_control`)
- [x] Tripods: place / ring / track a target / view / list / remove; `tripod_shots` multi-angle stills; **`multicam`** synced per-angle video via tick stepping
- [x] Player hotkeys: K drone pilot (WASD/Space/Shift/Sprint + mouse), Y place tripod, U cycle tripods, J record; HUD telemetry
- [x] Unfocused windows aren't FPS-throttled (inactivity limit = minimized only)
- [x] Tested live: aerial follow of a sprinting player + Lumens, dronie, top-down, 4-tripod stills, 4-angle 3 s multicam
- [x] 0.3.1: true-speed video. Frames stream to ffmpeg (no PNG per frame); `record` is real time (late frames repeated); renders keep the world in sync (tick-rate scaling + real-time pacing) with `world` = sync/step/frozen/free; timelapse only via `timelapse_interval`
- [x] Fix: the first frames of `capture_program` showed the pre-reset view (pre-roll at t=0), and orbits had occasional repeated frames (2-frame settle)
- [x] Camera props for behind-the-scenes shots (`props`): tripod/drone/rail models, client-only, seen only by crew cameras (never their own) and optionally the player
- [x] Camera Manager switch for props + Alt+P (0.3.3)
- [x] Docs bundled in the jar: `guide` tool for agents, /docs pages + Help link for players (0.3.4)
- [x] Install guide per launcher, secret-key explainer, Copy connect command (0.3.5)
- [x] Reliable first shots (0.3.7): captures wait for a frame actually drawn from the AI camera, and for terrain to finish rebuilding after a shader switch (Sodium-aware)
- [x] Camera props named after their camera; Jade shows the name with Lensbridge as the mod (0.3.8)

## 0.4: Showcase Stages for modmakers (owner's headline idea, 2026-11-09)

Turn the Mothlight QA stage into a reusable template so any modmaker can make a showcase of their own items, blocks and mobs at any size.

- [x] `stage_build {namespace, include, exclude, extra, backdrop, per_row}` (0.4.0): reads the mod's registries and builds the whole stage in one fast command batch:
  - neutral backdrop walls; world frozen first
  - mobs held still (NoAI) on pedestals; blocks on plinths; items in frames
  - built server-side, never block by block: directly on the integrated server in singleplayer, or via an optional server half of Lensbridge on dedicated servers
- [x] Each exhibit framed by measuring its model (auto-centre with a top-down second probe, so neighbours never block it)
- [x] `stage_shoot {orbits, elevation, fov}`: one still per exhibit, optional 360° orbits per mob, a contact sheet and index.md; `stage_clear`
- [ ] Any output size (needs offscreen hi-res rendering, see 0.6)
- [ ] Template file (`.lensbridge-stage.json`) to save, tweak and re-run a stage after asset changes
- [x] First real use: Mothlight, 53 exhibits (36 mobs incl. all 32 wild species as `extra` variants) in ~1.5 min

## 0.5: testing power

- [ ] **Event stream:** subscribe to chat, deaths, advancements, screen opens, entity spawns near the player (SSE on `/mcp` GET)
- [ ] `look_at_entity` / `follow_entity` (camera or player tracks a mob), `nearest(type)` helper
- [ ] `walk_to x y z` with simple pathing (straight line + jump), `interact_entity id`, `interact_block x y z face`
- [ ] Inventory and GUI: read container contents, click slots, craft by recipe id
- [ ] `world_query`: block states in a box, light levels, biome at position
- [ ] Assertions for scripted tests: `expect` (entity present, block state, chat line) with timeouts → pass/fail report
- [ ] A second "bot" client profile (offline-mode dev server) so tests don't take over the player's own game

## Next: Agentlink support (branch `agentlink-support`, not released)

- [x] Agentlink installed → Lensbridge registers its tools (bare names kept as aliases, ids `lensbridge.<tool>`), `/ui`,
      `/docs`, `/file` and its agent instructions with it over InterModComms, and starts no server of its own
- [x] Agentlink missing → built-in server, unchanged
- [x] Alt+C opens the Camera Manager on whichever server is live
- [ ] In-game check with and without Agentlink (owner's go-ahead needed)
- [x] Inset (`/lensbridge inset`, tools `inset`, `inset_snapshot`): picture-in-picture of a nearby player or mob.
      Tested 2026-11-13 on vanilla rendering (dev client) and on Sodium + Iris (shaders off and on) + Dynamic FPS,
      target up to 90 m away
- [x] Dynamic FPS: frames keep coming while Lensbridge captures, records or shows an inset (`FrameGuard`,
      `DynamicFpsMixin`); a skipped frame is never read back as a picture or left on screen
- [x] Inset camera collision (never inside walls, roofs, leaves)
- [x] Inset at 30 pictures a second (GPU texture copy, no readback; up to 60); the game camera is put back on the
      player after each hidden frame (Jade/WAILA and sound read it between frames)
- [x] Inset `eyes` mode, `full` view (the watching camera as the whole screen; Esc back), chase camera goes to the
      side when behind is blocked and falls back to eyes in a one-block space, night-vision lighting for the
      watching camera in the dark (`LightTextureMixin`), no first-person hand in full view (`GameRendererMixin`).
      Tested 2026-11-13 in the offline dev game
- [x] Far players: Agentlink `watch` with `view: "near"` puts the staff member there invisibly, then the inset works
- [ ] Carry to `mc/26.3` (only `UserControls` differs: 26.3 opens the URL with `Blaze3D.openUri`)
- [ ] Publish Lensbridge events on the bus (`lensbridge.capture_saved`, `lensbridge.recording_started/stopped`)

## Next: solid for release (owner, 2026-11-13: "we want lensbridge/agentlink to be a combo plugin (and standalones) so they need to be solid")

- [x] **Remove a camera in game** (owner: "I can place cameras but not remove them"; until now only the browser Camera Manager could). **Alt+X** removes the camera you are looking through, else one right where you are, else the one you look at, else the nearest within 5 blocks. `/lensbridge cameras` lists them with [remove] buttons, `/lensbridge cameras remove <name|all>`, `/lensbridge cameras undo`. Publishes `lensbridge.tripod_removed`. Built 2026-11-13, not yet tested in game
- [x] Bug audit findings (2026-11-13). Fixed and built 2026-11-13; **none of it tested in a live game yet**:
  - [x] One capture at a time: a global re-entrant lock around every capture sequence (`Capture.lock`); a second caller waits 30 s, then gets "Another capture is running". Alt+T, Alt+D and "Save my view here" use the camera only when it is on the player's screen
  - [x] `exit_camera` / "Back to my view" releases a hidden camera too (Esc and Backspace still only act on what is on screen)
  - [x] Alt+R releases a hidden camera first, leaves the HUD as it is so the REC line stays visible (F1 first for a clean video), prints failures as failures, and refuses to start while the last clip is still encoding
  - [x] Deleted cameras no longer come back: saving an edit of a removed camera, removing a camera that is being edited, and "Save my view here" on a stale card (`tripod_set_from_view` is update-only)
  - [x] Alt+X picks by name and from the on-screen view: looked-through, then right here (1 block), then looked-at with a clear line (16 blocks with props hidden, 48 shown), then nearest within 5
  - [x] `tripods.json`: bad entries skipped (damaged file copied to `tripods.json.broken-<time>`), atomic saves, save failures logged not thrown, `Tripods.all()` returns a copy
  - [x] Cameras carry their world (server address / world folder) and dimension; hotkeys, `/lensbridge cameras`, props, the manager and the default tool lists show only the current one; older cameras show everywhere
  - [x] Camera Manager reloads on a cheap signature poll, thumbnails are deleted with their camera, names are escaped in the page
  - [x] Leaving a world stops pilot mode, the camera, the recorder, the inset, an edit and held keys; respawn and dimension change do the camera / pilot / keys part
  - [x] Every restore step in thumbnails, renders, recordings and multicam runs whatever the others do; **Alt+Backspace** panic key
  - [x] `hold_keys` capped at 60 s and released when a screen opens
  - [x] Recorder: one token per recording
  - [x] Full-view inset stays out of hidden captures; `Inset.stop()` from the tool runs on the client thread
  - [x] `agent_inbox`: requests stay queued until a later poll acknowledges them (`ack` / `next_ack`; at most 3 deliveries)
  - [x] Empty or garbled `lensbridge.json` = defaults plus a `.broken` copy, atomic write; Alt+C and `/lensbridge connect` say why when the connection didn't start (port in use, disabled, Agentlink not listening)
  - [x] Hardening: `?token=` on `/file` only, output names sanitised, HTTP 400 for malformed JSON, warning for a non-loopback `host`; `scene`, `multicam`, `stage_*` and world=sync/frozen/step captures follow the server's AI-control rule
  - [x] `command` / `chat` refuse `agentlink confirm` / `agentlink cancel`; `screen_click` does not click in the chat screen
  - [x] Staff relay: staff-only events (staff chat, reports, moderation, player commands) go to moderate / admin only, using Agentlink's `eventTier` when it offers one; relayed calls time out after 25 s; pool of 4; payload limit counted in UTF-8 bytes
  - [x] `restore` tool and `/lensbridge restore`: unfreeze, `advance_time`, shaders, window size / fullscreen
- [ ] Regenerate `docs/TOOLS.md` with `tools/gen_tool_reference.py` against a running client (hand-edited for this change)
- [ ] Live test of everything above (owner's go-ahead needed to start a game)

Panic key checked 2026-11-13 (through the `press` tool): a 20 s recording from a previewed camera stopped 3 s in, the
camera was released and the chat line appeared. The same session showed real-time recordings were still throttled by
Dynamic FPS (44 fresh frames in 6 s): the frame guard now covers every capture sequence (`Capture.busy()`); 118 of 120
fresh frames afterwards with the window in the background.

Checked in the owner's game 2026-11-13 (one session): three captures at once all finished with whole pictures (capture
lock); kicked from the server with an inset open and a previewed director camera: both were gone at the disconnect
screen and the window showed it (no stuck stealth); a new camera is saved under its world (`mp:localhost`) and
dimension. Still not run: the panic key (needs a real key press), and the camera list in a second world.

### Known gaps from the 2026-11-13 audit (left for later)

- [ ] world=sync renders change `tick rate` for everyone on a multiplayer server
- [ ] `required: true` `@Redirect` mixins on `blitToScreen` / `glfwSwapBuffers` (prefer `@WrapWithCondition`); `LevelRendererMixin` should be `require = 0`
- [ ] Stealth is read separately by two mixins within one frame (latch it once per frame)
- [ ] `keepRunningUnfocused` forces `pauseOnLostFocus` off every tick
- [ ] No fallback server if Agentlink rejects the provider
- [ ] Camera names with spaces can't be removed by command, and a camera can be named "all"
- [ ] Camera names are still global across worlds (a name used in one world is taken in all); a server reached under two addresses counts as two worlds
- [ ] Tools share the one director camera: `tripod_shots` (and anything else that borrows it) releases it when done, so
      a `camera_look_at` + `screenshot` running at the same time from another caller captures the player's view. The
      capture lock keeps frames from mixing; it does not give each caller its own camera (seen 2026-11-13)
- [ ] Cameras saved before per-world cameras existed have no world and show in every world
- [ ] With no world open, `tripod_list` still lists cameras
- [ ] `restore` does not put back time of day or weather; a freeze made by `stage_build` is undone by `stage_clear`, not `restore`

## Minecraft 26.4 and 26.4.1 · 2026-12-20

- [x] Published Lensbridge 0.7.2 on [Fabric Release](https://github.com/joenilan/lensbridge/tree/mc/26.4-fabric) and [NeoForge Beta](https://github.com/joenilan/lensbridge/tree/mc/26.4). One jar per loader supports both game versions.
- [x] Checked saved camera isolation, name conflicts, synchronized export, tick-rate recovery and clean shutdown in both editions. The 1.21.11 and 26.3 builds remain separate.

## 0.7.2: the player sees every shot (2026-12-03)

- [x] Owner, 2026-12-03, during the Pondlight shoot: single screenshots showed nothing at all; the window sat on the
      player's own still view while a hidden camera took the shots, with no sign that anything was happening. Now,
      from an AI's first tool call until it has been quiet for 15 s: a banner across the top ("Lensbridge is
      shooting: please don't touch the game", the tool, shots so far, Alt+Backspace); the window shows the AI's
      camera live (config `showCameraView`, no first-person hand over it); each shot flashes in the bottom right
      corner for 6 s (a small copy of the captured picture, at most 4 a second); longer captures get the full card
      with the latest frame in it; then "done shooting, you can play". Dynamic FPS keeps drawing while it's up.
- [x] Self-check in any game, the owner's included: create `<game>/lensbridge/notice-check/` and what the window
      shows (overlay and all) is saved there once per phase (replaces `-PnoticeProbe`).
- [x] Inset picture: drawn on black with premultiplied blending (the sky has no alpha; the border colour showed
      through it).
- [x] Tested 2026-12-03 in the offline dev game with the owner's Sodium, Iris (no shader pack), ImmediatelyFast and
      Dynamic FPS (NeoForge's dev render validation `enableB3DValidationLayer` must be off for Sodium/Iris): banner,
      camera view, corner shots, card with frame and done banner all seen in self-check pictures; shots and video
      frames clean. To check in the owner's client with BSL.
- [x] Carried to mc/26.3 (a5a50c4) and published 2026-12-03

## 0.7.1: "don't touch" card while filming (2026-12-03)

- [x] Owner, 2026-12-03: a capture that takes over the window looked like a frozen, broken game. While an AI capture
      runs longer than 0.6 s, the window shows a dark "Lensbridge is filming / Please don't touch the game / it isn't
      frozen" card with the tool, seconds and frames so far and the stop key; then "done filming, you can play" for
      3.5 s. Never in captures: the finished frame is copied to a clean target before the card is drawn in a second
      GUI pass, and `Capture.grabImage` reads that copy. Shown through stealth captures too (MinecraftMixin and
      RenderSystemMixin let covered frames through). The player's own Alt+R recordings don't show it. Config
      `captureNotice` (default true); `-PnoticeProbe=<dir>` saves what the window showed, for checks.
- [x] Tested 2026-12-03 in the offline dev game: a 10 s `capture_orbit` showed the card (probe frame) and the done
      banner after; none of its 300 frames has the card. Not run: Sodium/Iris (the owner's client), stage_shoot, multicam
- [ ] Carry to mc/26.3

## 0.7: Promo Studio & Showcase Stage polish (2026-12-02)

- [x] Showcase Stage fixes from the Hoplight shoot:
  - [x] `stage_build` includes summonable `MISC` entity types that are living mobs (skipping projectiles, displays, vehicles, armour stands), so modded insects registered under `MISC` are discovered automatically
  - [x] Tiny-hitbox AutoFrame (`AutoFrame.probeDistance`, closer probe retry + relaxed tiny-blob floor, lower min `stage_shoot` / `capture_orbit` distance) so 0.4×0.25 insects frame cleanly
  - [x] Distant exhibits (>48 blocks from the player) move the flying player closer during `stage_shoot` stills/orbits so entities stay in tracking range, then return the player in `finally`
  - [x] Clean frozen-world entity discard (`stage_build` / `stage_clear`): teleport non-player entities into the void before `kill` so no death pose or poof cloud remains (and cuts the 4.5 s rebuild wait to 350 ms)
  - [x] Peaceful-difficulty monster guard: when a stage contains `MONSTER` exhibits in a Peaceful world (such as `test_world`), `stage_build` temporarily switches Peaceful → Easy and `stage_clear` restores Peaceful
- [x] Aiming & placement feedback:
  - [x] `look` raycasts from the player's eyes and reports the exact block + face hit (plus the adjacent block where `use` will place) or entity hit
  - [x] `press` (`use`) and `hold_keys` (`use`) snapshot before/after and report what block was placed or changed
- [x] Promo output & workflow tools:
  - [x] Optional `aspect` centre-crop (`16:9`, `1:1`, `9:16`, `21:9`, `4:3`, or `W:H`) on `screenshot` and `stage_shoot`
  - [x] `compare_sheet`: labelled side-by-side or grid comparison PNGs (title header, per-panel labels/captions, uniform aspect crop) in `captures/promo/`
  - [x] `reel_stitch`: stitch 1+ MP4 clips with crossfades (`xfade`), per-clip lower-third captions (ffmpeg-build-independent PNG overlays), trims, and optional `max_mb` size-targeted GIF export
  - [x] `shotlist_run`: run (and optionally save) reusable `.lensbridge-shots.json` shot lists with `@step_id` references between capture, `compare_sheet`, and `reel_stitch` steps
- [x] Carried to `mc/26.3`, built with Java 25, and smoke-booted cleanly (78 tools)
- [x] Regenerated `docs/TOOLS.md` against a live client (78 tools) and verified end-to-end in an offline creative `test_world`

## 0.6.5

Asked for by the insect-family thread with the owner's approval (2026-11-18): promo shoots entirely with Lensbridge
tools instead of one-off scripts.

- [x] Showcase Stage home scenes: an exhibit's own `floor`, `props`, `caption`, `flying`, `elevation`; `home_spacing`;
      `labelled_sheet.png` (name and caption bars, `sheet_columns`)
- [x] `test_skin`: opaque chequered outer skin layers for clipping checks (local player only)
- [x] `test_world`: create / leave / delete / list throwaway "Agent test ..." worlds, no menu clicking
- [x] Run 2026-11-18 in the offline dev game: test_world created and entered a flat creative world in 5 s from the
      title screen (commands worked), refused to delete "New World" and the open world, then left and deleted it; a
      stage of four vanilla mobs with home scenes (fox on podzol with berries, allay flying over moss, frog on mud,
      strider on netherrack) and the labelled 2x2 sheet; test_skin on, off. Not run: with the insect mods (their
      flying butterflies), with Sodium/Iris
- [x] Carried to mc/26.3 (with 0.6.3 and 0.6.4): builds; not run in a 26.3 game

## 0.6.4

- [x] A teleport that bypasses `command` — a datapack function, a command block, a plugin — is caught by a
      client-tick position-jump guard (more than 8 blocks in one tick), which starts creative flight before the fall.
      Tested 2026-11-15 in the offline dev client: a command block ran `tp @a 300 60 30` (not through `command`),
      Lensbridge logged the catch, and the player stayed at y=60 flying. Not run on a server or 26.3.
- [ ] Carry to mc/26.3

## 0.6.3

- [x] `command` starts creative flight before a tp/teleport (including `execute ... run tp`), so a staging teleport
      cannot drop a player who may fly; survival/adventure players are left alone and the tool result says which. Not
      run against a live client yet.
- [ ] Carry to mc/26.3

## 0.6.2

- [x] Public client API `api.LensbridgeClient` (`isPlayerHidden(Player)`, `isEntityHidden(Entity)`), asked for by the
      insect-family thread: Twiglight's shoulder Spectre floated where the hidden player's shoulder was. hide_player
      also hides anything riding the player now. Tested 2026-11-14 offline: a player on a pig is hidden, the pig
      stays. Not run: a real passenger on the player (vanilla can't put one there), the API called from another mod
- [ ] Carry to mc/26.3

## 0.6.1

- [x] `hide_player` on every capture tool (owner's request, 2026-11-14: "maybe hide me when screenshotting or using
      lensbridge?"), config default `hidePlayerInCaptures`. Held by the capture lock, so it ends with the capture,
      failed or not; the panic key also ends it. Tested 2026-11-14 in the offline dev game: director-camera
      screenshot with and without it (model, helmet, sword and shield gone, back afterwards), first-person screenshot
      (hand and items gone), a 2 s recording, a 6-frame orbit render, the player back after a failed capture and after
      the panic key during a recording. In the owner's game 2026-11-14 (Sodium + Iris, shaders on, singleplayer): the player, gear and their shader
      shadow are all gone with hide_player. Not run on 26.3
- [ ] Carry to mc/26.3

## 0.8: Hi-Res, Panoramas & Lighting Sweeps

- [ ] **Hi-res offscreen stills:** render to an offscreen framebuffer at arbitrary resolution (4K/8K) without resizing the window, with optional supersampling
- [ ] **Panoramas:** 360° equirectangular renders and 6-face cubemaps (vanilla title-screen panorama format)
- [ ] **Lighting / shader sweep tool:** shoot the same camera across multiple `scene look` presets (and shaders off/on) and emit a `compare_sheet` automatically
- [ ] **Per-entity "hold still":** freeze a single subject (NoAI + animation hold) without freezing the rest of the world
- [ ] **Showcase Stage templates:** export/import `.lensbridge-stage.json` stage definitions so a mod's full Showcase Stage can be re-shot after asset changes
- [ ] **Audio capture** for `record` (game audio → AAC alongside H.264)

## 0.9: Camera Manager Studio UI & Polish

- [ ] **Browser Studio UI:** visual rail keyframe timeline, shot-list runner, and interactive before/after comparison slider in `/ui`
- [ ] **Framing overlays:** optional rule-of-thirds, safe-area, and letterbox guides while previewing or flying the drone
- [ ] **Config screen:** in-game NeoForge config screen for port, capture directory, preview size, and `hidePlayerInCaptures`
- [ ] **Per-caller director cameras:** isolate concurrent camera callers instead of sharing one global director camera state
- [ ] **Mixin hardening:** replace `required: true` `@Redirect` mixins with `@WrapWithCondition` and make `LevelRendererMixin` `require = 0`
