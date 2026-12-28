# Lensbridge roadmap

Goal: an **in-depth, genuinely useful** film studio and AI bridge for (1) mod testing and (2) promo stills, comparison sheets, Showcase Stages, and video across Minecraft 1.21.11, 26.3 and 26.4 (26.4.x).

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

## 0.8.0-dev.13 · World effects

- [x] Stage pollen, fireflies, embers, mist and shafts in world space. Evaluate each layer on output time, independently of actor replay or gameplay ticks.
- [x] Add placement, timing, preview bypass, film and shot persistence, undo and a shared Sky & FX panel.
- [x] Test occlusion with an opaque wall and a bee between the camera and the effects.

On 2026-12-26 both Java 25 builds and 9,150 effect sampling checks per loader passed. A first Fabric capture crashed on the particle atlas lookup. Corrected it to use the atlas ID. Later Fabric 26.4 captures confirmed occlusion and three matched camera passes. NeoForge 26.4 tested the browser and two replay exports, including a hold. Fabric 26.4.1 tested the shader stack with Complementary Reimagined r5.9.3. The six final exports logged zero simulation ticks. Offline development clients used private Xvfb and software OpenGL. No installed-jar, hardware GPU, Vulkan, dedicated-server or NeoForge 26.4.1 check for this feature.

## 0.8.0-dev.12 · Atmosphere

- [x] Animate Overworld daylight, precipitation, mist and skylight across the full output timeline, including cuts, dissolves and replay holds.
- [x] Edit Sky presets and keys, preview stills, undo and carry the track in shot and film files.
- [x] Scope rendering to private singleplayer captures. Keep the world clock and weather independent.

On 2026-12-26 both Java 25 builds passed the camera and render checks including 7,320 atmosphere samples per loader. Fabric 26.4 exported matching noon, sunset and shower passes plus a two-camera dawn. A private X display stopped during an earlier test. Two subsequent Fabric 26.4 runs completed cleanly. NeoForge 26.4 checked the editor, rejected a missing replay and exported two held bee shots. Fabric 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 checked stills, a dissolve and a sunset export. The pack reduced the effect of mist and skylight. All seven final exports used zero simulation ticks. Offline software OpenGL on disposable worlds. No installed-jar, hardware GPU, Vulkan, dedicated-server or NeoForge 26.4.1 check for this feature.

## 0.8.0-dev.11 · Rack focus and replay shutter

- [x] Hold a two-shot while pulling focus in either direction. Interpolate optical power on the shot clock.
- [x] Expose a fraction of a frame with the replay shutter. Respect cuts, holds, reverse playback and the recorded pose rate. Combine time and aperture sampling in one pass.
- [x] Offer independent 60 fps recording, 20 fps output and 8 or 32 lens samples.

On 2026-12-26 both Java 25 builds passed the camera and render checks, including 1,001 focus positions and 14,040 shutter rays per loader. Fabric 26.4 exported four matched passes at 20 fps. NeoForge 26.4 checked the editor and exported a 32-view reverse pull with a replay hold after a staging rerun. Fabric 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 checked combined lens and shutter frames and a dissolve, then exported a shutter clip at 12 fps. All six replay exports used zero extra simulation ticks. Offline software OpenGL on disposable worlds, removed after testing. Staging still logged missing villager trade tags. No installed-jar, physical GPU, Vulkan, dedicated-server or NeoForge 26.4.1 run for this slice.

## 0.8.0-dev.10 · Colour lab

- [x] Grade individual shots with exposure, contrast, warmth, saturation, split tone, fade and vignette. Compare on a single monitor frame with a wipe, histogram and five starting looks.
- [x] Save colour with shot lists, drafts and films. Grade each side of a dissolve before blending. Ease colour with the lens during glides.
- [x] Keep normal game rendering and the player's settings unchanged.

On 2026-12-26 the Java 25 builds and checks passed on both loaders, including grade validation, pixel tests and 240 transition cases per loader. Browser and Java transforms matched on 304,024 identical input pixels for each of six looks including Original. Fabric 26.4 made four 96-frame exports from one take. NeoForge 26.4 exported a four-shot film and a handoff, and passed desktop and narrow browser editing, undo and file round trips. Fabric 26.4.1 exported 48 frames at 12 fps with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3. The seven replay exports consumed zero extra world or particle ticks. Tested on offline development clients using software OpenGL. Disposable worlds removed. Staging logged the existing missing villager trade tags. No installed-jar, physical GPU, Vulkan, dedicated-server or NeoForge 26.4.1 check for this slice.

## 0.8.0-dev.9 · Two-subject tracking

- [x] Center a two-shot and widen the vertical field of view to fit both actors after crop and roll.
- [x] Hand off Aim, Follow and autofocus in either direction with a shot-relative midpoint. Support single-key film holds and independent replay timing.
- [x] Keep pair selections in local drafts, undo and film clips. Show the handoff interval on the camera timeline.
- [x] Add `tools/PairCheck.java` for 7,560 projected compositions and 5,005 handoff samples on the development runtime classpath.

Private software OpenGL checks on Fabric and NeoForge 26.4 compared both directions against solo frames, checked a frozen crossing and a one-key film hold, and exercised landscape and portrait framing. Fabric exported three views of one recording. NeoForge exported an arc and a three-shot sequence with dissolves. Fabric 26.4.1 exported a second arc with Iris and Complementary Reimagined r5.9.3. The six exports advanced the simulation by zero ticks. The private browser checks included film editing on NeoForge and handoff controls on Fabric with shaders. These checks cover two staged bees. Actor overlap, obstructions and details outside body bounds still need visual review.

## 0.8.0-dev.8 · Time remapping

- [x] Separate the recorded cast clock from the camera path. Map output frames to source poses with holds, reverse segments and easing.
- [x] Add Freeze frame, Hold & release, Slow pass and Boomerang. Scrub the timing graph and compare the edit frame with the recorded frame.
- [x] Sample replay filmstrips at the actual film position, including transitions and repeated cameras.
- [x] Check 18,000 time samples across 1–60 fps, edge cases and invalid maps in `tools/TimeMapCheck.java` with compiled classes and Gson on the classpath.

On a private Fabric 26.4 garden set, a four-second take captured 192 poses of two bees in 80 world ticks. A seven-second camera sweep and a four-second fixed view used zero further simulation ticks. The fixed-camera checks at edit frames 50, 84 and 117 matched the reference pose at source frame 51. NeoForge 26.4 exported a tracked slow pass and a reversal through a nine-frame dissolve. Both loaders passed desktop and phone-width editor checks. Fabric 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 exported a 96-frame orbit at 16 fps. All runs used offline software OpenGL. Recordings remain session-only and cover the actors listed in dev.7.

## 0.8.0-dev.7 · Scene replay

- [x] Record nearby mobs, item drops and projectiles into one bounded, session-only take in private singleplayer. Hold simulation while refilming from new angles.
- [x] Add source scrubbing, reverse, Fit shot, tracking and continuous shot-sequence sampling through transitions.
- [x] Test replay indexing at recording and delivery rates from 1 to 60 fps with `java -cp build/classes/java/main tools/ReplayCheck.java`.
- [ ] Broader world history remains open, including particles, block changes, players and sound.

Private offline checks used Mesa llvmpipe OpenGL. A four-second garden take spent 80 simulation ticks. Fabric 26.4 exported the same 96 frames from the front and above. NeoForge 26.4 exported a tracked view and a reversed edit with an eight-frame dissolve. All four exports spent zero world and particle ticks. Fabric 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 also recorded 96 frames and exported a 12-frame reverse sample at 8 fps. The browser checks covered source switching, fitting the shot and a phone-width layout.

## 0.8.0-dev.6 · Tracking and choreography

- [x] Check block clearance for each tracked view. Move closer as an obstacle approaches and return to the authored distance without changing the keys.
- [x] Place a tracked subject on either horizontal third of a level shot. Preserve the choice in local drafts, films, undo and camera takes.
- [x] Fix Fabric camera projection so the selected field of view reaches the projection matrix. Leave camera restoration on the player’s own lens.
- [x] Coordinate up to eight tagged bees from one data pack with separate paths and start delays.
- [x] Give private test world creation its minute-long wait during initial generation. Keep the default ten-second wait for other game calls.
- [ ] Add automatic lead room and extend the set tools to other creatures, actions and lighting. Two-subject framing landed in dev.9.

On 2026-12-26, offline Fabric and NeoForge 26.4 both passed direction, undo, draft and mobile controls. On both, landmark matching put the frame center at 33.3% and 66.7% after reframing, and changing the field of view from 72 to 32 degrees gave 2.534× magnification. Matched Fabric shots with and without avoidance each exported 96 frames and advanced the world and particles by 80 ticks. The post obscured the subject at F56 only with avoidance off.

The two-bee edit reached both endpoints after 80 world and particle ticks on NeoForge 26.4 (96 frames at 24 fps) and Fabric 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 (80 frames at 20 fps). An initial world creation timed out before the timeout change. One shader run lost its private X display after 49 frames. The new display at 640×360 completed the whole run. All disposable sets were removed. These software OpenGL development runs did not test installed jars, dedicated servers, Vulkan or physical GPUs. NeoForge 26.4.1 was not rerun for dev.6.

## 0.8.0-dev.5 · Editing and flight

- [x] Add incoming dissolves, black and white dips and smooth camera glides. Step through transitions and export without changing the world clock.
- [x] Build thumbnails from real camera samples, show cut positions and drag shot lengths and transition handles. Keep edits portable and undoable.
- [x] Provide a source tool for staging one bee on a timed path with natural wing animation.
- [x] Add horizontal thirds and continuous block avoidance for tracked shots in dev.6.
- [ ] Extend the actor replay introduced in dev.7 to additional world events.
- [ ] Add letterboxing.
- [ ] Extend the multi-bee choreography to other actors, actions, weather and lighting.
- [ ] Mix synchronized game audio, ambience, narration and supplied music with waveform tracks in the editor.

Production target: film a nature short with fireflies at dusk, moths at lanterns, a mantis in foliage and drifting particles.

On 2026-12-26 both offline builds passed the 5,760 camera samples and the four transition checks at 1–60 fps with lengths of 2–28 frames. Fabric 26.4 exported the 96-frame wing comparison and transition take with 80 world and particle ticks per take. Fabric 26.4.1 exported 192 frames at 24 fps and ½× from the generated pack. The bee reached the end at tick 80. NeoForge 26.4 passed filmstrip, handles, undo, save/reopen and browser MP4 checks. NeoForge 26.4.1 with Sodium, Iris, Dynamic FPS and Complementary Reimagined r5.9.3 exported 12 frames at 8 fps with 30 world, particle and item ticks. These checks used development clients on software OpenGL. Disposable worlds were deleted. Offline Realms and data pack reload warnings remained. No dedicated server, physical GPU or Vulkan test.

## 0.8.0-dev.4 · Shot sequencer

- [x] Build a film from up to 24 independent shots with frame lengths, selected subjects and hard cuts.
- [x] Step through frames, reorder, copy, replace, rename, undo and save the edit.
- [x] Play or export the whole edit through one camera program and one world clock.

On 2026-12-26, offline Fabric 26.4 exported a 96-frame film at 24 fps with cuts at
F28 and F68. The middle shot used live Follow. World, particle and dropped-item
counters all advanced 80 ticks. A separate NeoForge 26.4.1 shader smoke test with
Complementary Reimagined r5.9.3 exported 10 frames at 8 fps, advancing all three
counters by 25. The editor passed order, length, undo and save/reopen checks on
Fabric and NeoForge 26.4. Both development clients used Mesa llvmpipe OpenGL.
The garden data pack reload still logged missing trade_rebalance tags. Installed
profiles, physical GPUs, Vulkan and dedicated servers were not tested.

## 0.8.0-dev.3 · Frame-synchronized Director exports

- [x] Match world steps and client particle ticks to the MP4 frame clock in private singleplayer. Interpolate tick-driven animation between steps.
- [x] Keep one simulation instant across lens samples and restore the original freeze setting.
- [x] Add slow motion, fast motion, hold and an explicit Live mode. Show the tick budget before exporting.
- [ ] Player movement independent of vanilla freeze rules and shader-specific clocks remain separate work. See dev.7 for actor replay.

On 2026-12-26 the [timing check](docs/DIRECTOR_SYNC_CHECK.md) ran in offline
development clients on Mesa llvmpipe OpenGL. Fabric 26.4 exported the garden flight at
24 fps. Four seconds at 1× took 35 seconds to render and produced 96 frames, 80 server
ticks, 80 particle updates and a dropped diamond aged 80 ticks. NeoForge 26.4
passed the eight-sample lens and lost-subject recovery checks. With Complementary
Reimagined r5.9.3 on 26.4.1, Fabric at 8 fps and NeoForge at 4 fps both advanced
25 ticks at 1× and 13 at ½× during a 1.25-second arc. The test garden reload still
logged missing `trade_rebalance` tags. Installed jars, physical GPUs, Vulkan and
dedicated servers were not tested for this preview.

## 0.8.0-dev.2 · Moving subjects

- [x] Subject picker, identity checks, live aim, translated follow paths and autofocus.
- [x] Hold, push, arc, orbit and rise presets produce standard editable keys.
- [x] Capture the camera during a live take and detach its sampled path from the subject.
- [x] Fit generated camera moves to solid-block clearance at planning time.
- [ ] Extend dev.7 actor replay to more world events. Tracked shots gained obstacle checks in dev.6.

On 2026-12-26 both loaders entered and exited offline test worlds on Mesa llvmpipe OpenGL.
On 26.4 without shaders we checked the editor, recorded a six-block flight, lost the subject
and replayed the saved camera path. On 26.4.1 with Complementary Reimagined r5.9.3 we checked
all five generators, an arc export, playback and manual framing. Fit reduced the garden orbit
from 4 to 2.75 blocks in all four runs. Reloading the garden data pack logged missing
`trade_rebalance` villager tags. The camera tests passed. These were development clients.
Installed jars, hardware rendering, Vulkan and dedicated servers remain unverified for dev.2.

## 0.8.0-dev.1 · Director Mode

- [x] Editable timed shots, six transitions, local drafts, portable JSON and in-game playback.
- [x] Camera thumbnails with optional refresh, aspect framing, guides, sampled focus and MP4 export.
- [x] Camera cage, matte box, monitor, tally, extendable legs, visible dolly and jib, three finishes, banked rotors and independent gimbal.
- [ ] Release checks on packaged builds and the other supported editions. The 26.4.x preview stays local.
- [ ] Explore continuous multicamera video, moving rig props and broader world history separately.

### Development checks on 2026-12-26

Both offline client runs used private Xvfb and software OpenGL (Mesa llvmpipe). Each created a fresh creative world, exercised the editor against the local bridge, left the world, deleted it and exited cleanly.

- 26.4 with Fabric Loader 0.20.1 and Fabric API 0.169.4+26.4, without optional graphics mods. Checked the six aspect modes, key editing, undo, JSON import, automatic release after playback, refreshed thumbnails and a downloaded 480 × 480 MP4 with six frames.
- 26.4.1 with Fabric Loader 0.20.1 and Fabric API 0.170.0+26.4.1, Sodium 0.9.4, Iris 1.12.5, Dynamic FPS 3.11.11 and Complementary Reimagined r5.9.3. Checked all three supports and finishes, a banked drone, focus sampling, playback and stop, a four-frame 852 × 480 MP4, key dragging, undo, a restored browser draft and the 390-pixel layout.
- The local 26.4 jar contains the editor, Director classes and 27 validated model definitions. The in-game runs used development classes. No dedicated server, physical GPU or Vulkan run was part of this preview.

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
- [x] Quote names with spaces and the literal `"all"` for single-camera removal.
- [ ] Camera names are still global across worlds (a name used in one world is taken in all); a server reached under two addresses counts as two worlds
- [ ] Tools share the one director camera: `tripod_shots` (and anything else that borrows it) releases it when done, so
      a `camera_look_at` + `screenshot` running at the same time from another caller captures the player's view. The
      capture lock keeps frames from mixing; it does not give each caller its own camera (seen 2026-11-13)
- [ ] Cameras saved before per-world cameras existed have no world and show in every world
- [x] With no world open, local camera lists are empty and local removal selects nothing.
- [ ] `restore` does not put back time of day or weather; a freeze made by `stage_build` is undone by `stage_clear`, not `restore`

## 0.7.2+mc26.4: Minecraft 26.4 / 26.4.1 on Fabric (2026-12-19)

- [x] Fabric-only 26.4 port on branch `mc/26.4-fabric` (Fabric Loom 1.19.7, Gradle 9.8.0, Fabric API 0.169.4+26.4,
      Loader 0.20.1, Java 25). Accepts every 26.4.x (Fabric dependency `~26.4`; stores list 26.4 and 26.4.1).
- [x] Replaced NeoForge hooks with Fabric APIs and mixins: client/server entrypoints, tick/chat/frame/screen/movement/
      respawn/connection hooks, client commands (`FabricClientCommandSource`), networking (`PayloadTypeRegistry`,
      `ClientPlayNetworking`, `ServerPlayNetworking`), simple TOML server config and optional `fabric-permissions-api`
      (boolean nodes `lensbridge.free_cameras`, `lensbridge.ai_control`, `lensbridge.server_agent.read/moderate/admin`).
- [x] 26.4 changes: `GuiPipeline`/`TextureResources` capture-notice texture, static `test_skin.png` resource,
      `StringArgument`/`SuggestionContext`, `Mth.clamp`/`mayfly`/`Window` accessor fixes; vanilla `KeyMapping` has no
      Alt modifier/conflict context, so the small key mappings are polled with Alt held in game.
- [x] Known Fabric gaps: Agentlink InterModComms integration is unavailable (built-in bridge always runs); inset remains
      stubbed (as on 26.3); server config has no per-world synced override.
- [x] Tested 2026-12-19 in the offline Fabric 26.4 dev game (flat creative `test_world` created and deleted): 78 tools,
      chat/system log, screenshot, camera FOV + roll, test_skin (opaque chequer verified), tripod place + multi-angle
      stills/contact sheet, scene freeze/restore, drone dronie screenshot, 12-frame `capture_orbit` MP4 + contact sheet,
      `stage_build`/`stage_shoot` + 2-angle `multicam` MP4s; images verified. Repeated with Sodium 0.9.4, Iris 1.12.5
      and Dynamic FPS 3.11.11 loaded, Iris shaders toggled off/on through Lensbridge with Complementary Reimagined
      r5.9.3 (screenshots and MP4s verified). Not run: dedicated server/multiplayer, physical Alt+ keyboard hotkeys.
- [x] Stop the built-in HTTP server on Fabric CLIENT_STOPPING. This fixes the post-main shutdown watchdog crash on both game versions.
- [x] Checked the packaged 0.7.2 Fabric jar on 26.4 and 26.4.1 on 2026-12-20. Install Fabric Loader 0.20.0 or newer and Fabric API for your exact game version. We tested Loader 0.20.1 with API 0.169.4+26.4 on 26.4 and 0.170.0+26.4.1 on 26.4.1.
      Each version passed twice on X11 with Mesa llvmpipe OpenGL, once without extras and once with Sodium 0.9.4, Iris 1.12.5, Dynamic FPS 3.11.11 and Complementary Reimagined r5.9.3.
      Each run entered and deleted two disposable worlds, moved and released the camera, exported a 12-frame orbit with 12 distinct decoded frames and exited normally.
      Native Vulkan and dedicated servers remain unverified.
- [x] Reject placement, ring and rename collisions before writing. Scope edits and removals to the loaded world and dimension unless a group or bulk removal explicitly requests all worlds.
- [x] Restore the original tick rate on the same connection after a synchronized render, including encoder failure. Shared server timing still changes during the render.
- [x] Published the [26.4 / 26.4.1 Fabric release](https://apps.zombie.digital/lensbridge) on 2026-12-20. Submitted the same file to Modrinth and CurseForge.

### Camera and export regression checks for 26.4.x

Use only an empty disposable profile. Check each game version with and without the shader stack.

1. In world A, create `g_one`, `g_two` and `ring_2`. Try renaming `g_one` to `g_two`, placing a second `g_two` and creating a four-camera `ring`. Check that each fails and the saved list is unchanged, including no partial `ring_1`.
2. Rename to a free name and nudge it. Remove `ring_2`, create the ring again and remove its group. Confirm the other cameras remain. In the command parser, quoted `"all"` must select one camera and plain `all` must select bulk removal.
3. Leave the world. The default list should be empty. Named, group and bulk removal must leave the all-world list and saved file unchanged. Create world B, try to reuse a name from A, and check that removing a local group or all local cameras leaves A untouched. Explicit cross-world removal should still work.
4. Set `/tick rate 31.5`. Export a synchronized orbit and check the server log for a temporary change followed by 31.5. Repeat with a test encoder that consumes the frames then exits unsuccessfully. Confirm the original rate returns and the next real export succeeds.
5. Decode the video, delete both test worlds and verify a clean client exit.

## 0.7.2+mc26.3: the player sees every shot (main's 0.7.1 and 0.7.2, carried 2026-12-03)

- [x] Same behaviour as main's 0.7.1 ("don't touch" card) and 0.7.2 (banner while an AI works, the AI camera live in
      the window via `showCameraView`, each shot in the bottom right corner, the full card with the latest frame for
      captures over 0.6 s, the "done" banner, self-check folder `<game>/lensbridge/notice-check/`). Config
      `captureNotice` and `showCameraView`, both default true.
- [x] 26.3 specifics: the GUI is extracted before `GameRenderer.render()` and `GuiRenderer.render()` resets its state,
      so GameRendererMixin hooks just before `GuiRenderer.endFrame()`, copies the finished frame into a clean
      `TextureTarget` (`copyColorFrom`), extracts the overlay into the now empty GUI state with a
      `GuiGraphicsExtractor` and runs `GuiRenderer.render()` again. There is no buffer-swap redirect on 26.x: during
      a stealth capture MinecraftMixin normally presents its held copy of the player's last frame; while the overlay
      is up it presents the overlaid frame instead. Capture still reads the clean copy. `Screenshot.takeScreenshot`
      already makes every pixel opaque on 26.x, so the corner picture needs no alpha fix. Main's Inset blending fix
      does not apply (the inset is not implemented on 26.x).
- [x] Tested 2026-12-03 in the offline 26.3 dev game (vanilla renderer, flat test world, deleted after): camera_set,
      three screenshots and a 120-frame `capture_orbit`; the self-check pictures show the banner over the AI camera's
      live view with the corner shot, the card with the latest frame, and the done banner; the screenshots and video
      frames have none of it. Not run: Sodium/Iris/Dynamic FPS on 26.3, stage_shoot, multicam.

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
