# Lensbridge agent guide

You are driving a **live Minecraft client** that a person may be playing or watching. Lensbridge gives you eyes (game-only screenshots), cameras (director camera, tripods, drone), staging (time, weather, freeze) and capture (stills, orbits, rails, drone shots, multicam, real-time video). This guide is how to use it well. The full tool list with arguments: call `guide {"name":"tools"}` (also in docs/TOOLS.md, and at http://127.0.0.1:25599/docs/tools).

---

## Director Mode in the 0.8 preview

### Export recovery

A replay still starts at its requested time, including when the opening shot tracks an actor unavailable at frame zero. Director checks for player cancellation during encoder writes, flush and final processing. Allow 30 seconds per blocked write or flush, and up to five minutes for final processing. On failure check `status` and the camera before retrying. Preserve a world that was already frozen.

### World effects

Use the optional top-level `effects` field on `director` with `frame` or `export` in a private singleplayer Overworld. Control permission is required. Supply `keys` or `shots` as usual. The optional sky track is independent. Omit both to use the normal scene.

```json
{"effects":[{"kind":"pollen","x":-3,"y":7,"z":-2,"radius":2,"height":3,"to":0.63},{"kind":"fireflies","x":-3,"y":7,"z":-2,"from":0.38,"seed":31}]}
```

Supply 1–8 objects. Require `kind` (pollen, fireflies, embers, mist or shafts) and a world-space base `x,y,z`. Radius and height default to 3 blocks each (0.1–16). Strength defaults to 1 (0–1), rate to 1 (0–4), integer seed to 1 (0–65535). The normalized window defaults to `from: 0` and `to: 1` with start strictly before end. Each interior edge fades over 8% of the film or half the interval, whichever is shorter.

The renderer evaluates absolute output time per lens sample, including both sides of dissolves. Cues neither advance nor read the gameplay particle clock. Use rate zero to hold the pattern. Allow for radius, drift and sprite size when staging behind a subject. Compare a reference frame with effects omitted. Mist and shafts are depth-tested sprites with no physical light transport.

### Atmosphere

For `director` with `action` set to `frame` or `export`, add a top-level `atmosphere` array alongside `keys` or `shots`. Requires control in a private singleplayer Overworld. Omit the field to use the current environment. Never issue time or weather commands to approximate this effect.

```json
{"atmosphere":[{"at":0,"day":11000,"ease":"linear"},{"at":0.65,"day":12600,"rain":0.25,"fog":0.12},{"at":1,"day":16500,"light":0.85}]}
```

Use 1–24 keys. Position `at` starts at zero and strictly increases up to one, as a fraction of the complete output duration. The last value holds. Each key needs integer `day` in 0–23999 (0 sunrise, 6000 noon, 12000 sunset, 18000 midnight). Interpolation takes the short route, forward on a half-day tie. Optional `rain` and `fog` are 0–1 and default to 0. Skylight multiplier `light` is 0.2–1.5 and defaults to 1. Outgoing `ease` accepts `smooth` (default), `linear` and `hold`.

The same output instant drives both sides of a dissolve, including shutter samples. Replay remapping affects the actors independently. Use `speed: 0` for a frozen world export without replay. Check a still with the intended shader pack. Live playback and recording use the world sky.

### Rack focus and replay shutter

Bind two living actors from `subjects` as for a two-shot. Set `subject.pairMode` to `rack_a_to_b` or `rack_b_to_a` and keep autofocus enabled. The midpoint is `subject.passAt` (0.2–0.8, default 0.5). A smooth 36% window interpolates reciprocal depth between the two actors projected onto the camera axis. Pair framing is independent of focus. Set a nonzero `aperture` to see the pull. The camera take records the resulting focus distances.

For replay blur, capture with `director {"action":"record_scene","seconds":2.4,"fps":60}`. Add the following fields to a shot or film request with the returned replay ID. Use the same output rate for `frame` and `export`.

```json
{"fps":20,"aperture":0.05,"lensSamples":8,"shutter":360}
```

- `shutter` is 0–360 degrees, default 0. Positive angles require replay. Each exposure opens at the output timestamp for `shutter / (360 × fps)` seconds. A pinhole uses four evenly spaced midpoint samples. An open aperture uses 8 or 32 joint samples over time and lens area. Shutter samples accumulate in linear light before grading. A dissolve renders both sides using identical pose times.
- Each ray stays on its side of film and key cuts. A final partial exposure holds the last available pose. The start of every exported frame must still fit the replay. Time maps evaluate fractional output positions during the exposure, rounded to existing source poses. Ordinary replay steps at the recording rate, including in reverse.
- The shutter integrates recorded states and camera motion. It never generates missing wing poses or advances the world. Check the source rate, shutter angle and output rate together. A 60 fps recording at 20 fps with a 360° shutter samples three source poses per frame. Fast movement can still show discrete outlines. Start with Quick, then preview a Fine frame if the defocus is too coarse.

### Shot colour

For a Director Mode `frame` or `export`, add an optional `grade` beside `keys`. In a film, put it inside each graded shot. The following example samples Lagoon at the first key.

```json
{"action":"frame","keys":[{"x":0,"y":72,"z":4,"yaw":180}],"grade":{"exposure":0.25,"contrast":23,"warmth":-21,"saturation":12,"split":89,"fade":19,"vignette":46}}
```

All fields are numeric and default to zero. Exposure spans −2 to +2 approximate stops on display RGB. Contrast, warmth, saturation and split take −100 to 100. Positive split adds teal shadows and gold highlights. Saturation −100 produces monochrome. Fade and vignette take 0 to 100. An empty object or an omitted grade leaves pixels unchanged. Unknown fields and out-of-range values are rejected.

Grades apply after lens integration and cropping. A dissolve grades each side separately. Black and white dips retain their solid midpoint. A glide eases the seven values with the lens. Live `play` is ungraded. Compare with a fresh monitor capture before export.

### Scene replay

Only record when authorized to advance the private world. Require camera and control access and `/tick` permission. Stage the action within 32 blocks of the player. Leave the player in their own view and keep the game unpaused. A frozen world is fine. Real simulation steps happen even if a recording later fails.

- Inspect `director {"action":"scene_info"}` first. An empty object means no take. A successful `director {"action":"record_scene","seconds":4,"fps":24}` replaces the last take and returns `id`, `fps`, `frames`, `actors` and `poses`. Stay within 1–60 fps, 0.5–30 seconds, 2–720 frames, 24 actors and 12,000 poses.
- Add `replay` with the exact returned ID to `frame` or `export` alongside ordinary keys or shots. Optional `inFrame` is zero-based. With `reverse:true` it defaults to the final sample. Source index is the in point plus or minus `floor(time × source fps)`. The monitor holds the nearest endpoint. Exports reject overruns before opening a video. Both sides of a transition share one source sample. Replay holds the world clock, overriding `speed`.
- Reuse a recorded mob's live binding for tracking while it remains available. Use detached keys for vanished actors. Mobs, item drops and projectiles are visual samples only. Players, particles, terrain changes and audio are excluded. The server stays at its current state. Live `play` does not accept a replay.
- Discard your own take with `director {"action":"discard_scene","replay":"<id>"}` when finished. Reloading resources or leaving the world expires it. Never treat a replay ID as portable.

### Time mapping for replay

On `frame` or `export` with a valid `replay` ID, omit `inFrame` and `reverse` when using `timeMap`. Keep the same output `fps` on monitor and export requests. For example, add these fields to a seven-second shot with 96 recorded frames.

```json
{
  "fps": 24,
  "timeMap": [
    {"at": 0, "source": 0, "ease": "out"},
    {"at": 50, "source": 51},
    {"at": 117, "source": 51, "ease": "in"},
    {"at": 167, "source": 95}
  ]
}
```

Supply 1–64 points. Use whole, zero-based output frames for `at`, starting at zero and strictly increasing within the 7,200-frame and 300-second limits. Each `source` is a whole recorded frame. A single point freezes the take. Equal source values hold the pose, and descending values reverse the action. Each outgoing segment uses `linear` by default or accepts `in`, `out` or `smooth`. Sampling rounds to the nearest output frame, then the nearest recorded pose, and holds the last point. Camera time keeps moving forward, including both sides of a dissolve. To change the output duration, change the keys or shot lengths and adjust the map accordingly.

### Camera views and exports

Use `director` with `action: "view"` to inspect the visible pose. Only use a player angle when explicitly requested. Compose with independent world coordinates or saved tripod poses. Release active free cameras before requesting a frame. A small request for a stationary scene looks like this.

```json
{"action":"frame","aspect":"2.39:1","time":1.5,"aperture":0.025,"keys":[
  {"time":0,"x":0,"y":65,"z":0,"yaw":170,"pitch":4,"fov":55,"focus":3,"ease":"smooth"},
  {"time":3,"x":2,"y":65,"z":0,"yaw":-170,"pitch":4,"fov":50,"focus":9}
]}
```

Adjust coordinates and angles for the actual scene. The response includes an inline JPEG. No preview file is written. Use `export` on the same keys with `fps` and `name` for an MP4. A nonzero aperture uses 8 or 32 lens views. Prefer replay or a frozen scene. `play` takes over the game view until the last key or `stop`. Live playback and monitor requests leave the clock alone. Ask before taking over a player's view.

The `props` tool accepts `rig` and `skin` for session-wide support and finish. Parked drones accept optional pitch and bank after yaw. Include `director` in the crew for behind-the-scenes monitor frames. Cameras near the lens are hidden to avoid shooting through a prop.

### Multi-shot edits

For `director` actions `frame`, `play` and `export`, pass `shots` instead of top-level `keys`. Each shot has a positive whole `frames` count, local `keys` starting at zero, and optionally `name`, `subject` and `grade`. Put tracking on the shot that uses it. Use a recorded path for portable motion. Recording is available on individual moves only.

```json
{"action":"frame","time":1,"fps":24,"shots":[{"name":"Wide","frames":24,"keys":[{"time":0,"x":0,"y":9,"z":7,"yaw":180}]},{"name":"Detail","frames":36,"keys":[{"time":0,"x":2,"y":8,"z":3,"yaw":150},{"time":2,"x":1,"y":8,"z":2,"yaw":160}]}]}
```

This samples the first frame of Detail. The cut is at F24. A move stretches across its assigned length, and a one-key shot holds. Use one fps for preview, playback and export. Limits are 24 shots, 128 keys per shot, 7,200 frames and 300 seconds total. The editor saves names and drops world-local bindings from portable JSON. A synchronized film export steps the world continuously through cuts. Check both sides of a cut using times `(F-1)/fps` and `F/fps` in a frozen world.

On a shot after the first, add `"transition":{"type":"dissolve","frames":10}`. Other types are `black`, `white` and `glide`. Omit the field for a cut. Use 2 through the shot’s frame count, inclusive. These frames are inside the new shot. The outgoing camera holds its end pose and keeps tracking while the new shot moves. With Sync, both views use the same world instant. Live gameplay shows camera glides and hard cuts. Use `frame` or `export` for image blends. For a dip starting on frame F of length N, inspect the solid frame at `(F + floor(N/2) - 1)/fps`.

### Stage a flying bee in a disposable set

Minecraft 26.4 marks a teleported bee grounded. A stationary grounded bee holds its wings still even when the script moves it every tick. For a staged flight, restore `OnGround:0b` **after** every teleport in the same function. Leave ordinary bees and the player’s settings alone.

The optional source tool `python3 tools/bee_flight.py flight.zip` generates a data pack for one bee, with no automatic startup. The default path runs for 80 ticks near (0, 8, 0). For a different set add `--keys path.json`, a list of 2–128 absolute `[tick,x,y,z,yaw]` keys. Begin at tick zero and increase to at most 1200. Check the interpolated route for obstructions and keep it in loaded chunks.

1. Work only in a fresh private Overworld set, freeze the world, put the new zip in its datapacks folder and reload. Spawn exactly one staged bee with `summon bee -2.72 7.7 0 {NoAI:1b,NoGravity:1b,Tags:["lb_flight"]}`.
2. Run `function lb_flight:start` once. Export a synchronized film covering the full path before running it again. At 24 fps, 80 ticks take 96 frames at 1× or 192 frames at ½×.
3. Inspect consecutive close-up frames and check the final position. The actor remains at the end. Leave and delete the disposable world when done.

For coordinated flights use `python3 tools/bee_flight.py duet.zip --cast tools/garden_duet.json` instead of the single-bee pack. The file maps 1–8 unique names to `keys` and an optional nonnegative integer `delay` in world ticks. Use lowercase letters, digits and underscores, starting with a letter (24 characters maximum). The last key plus its delay must be at most 1200 ticks. Both pack variants use the same namespace. Install only one at a time.

In a fresh, frozen test set, summon one NoAI, NoGravity bee per name. Use `Tags:["lb_flight.sun"]` for Sun and `Tags:["lb_flight.honey"]` for Honey. For the sample film the adult bees use scales 1.65 for Sun and 1.4 for Honey. Place each at its first key before running `function lb_flight:start` so the client starts at the correct position. The function positions all actors at tick zero. Honey waits eight ticks while Sun moves. Both reach their last key at tick 80. A missing actor is skipped. Check every tag and position before filming and after export. Let one schedule finish before restarting.

### Timing an MP4

For `director` with `action: "export"`, the default `speed: 1` advances 20 simulation ticks per video second. Use `0.25`, `0.5`, `2`, `4` or `0` (hold) to retime the world independently of the camera. These require private singleplayer with control and `/tick` permission. Time advances even from a frozen start. On exit the original freeze setting is restored. No world state is rewound. For LAN, remote servers or worlds without permission, explicitly choose `speed: -1` (Live) only when real-time advancement during a slow render is acceptable.

Stage scripted action against game ticks in a frozen disposable world. Export the whole take in one request. Independent `frame` calls do not step the world. For N frames the camera samples at i / fps from i = 0 through N − 1. Sync advances to the end of the last interval, rounding up to a whole tick. All aperture samples share the same instant. Check the `Director sync` log line for actual server and particle counts. A clock mismatch fails the export. Clock control applies to this tool only. Players, shader effects and mod animations using separate clocks may move independently.

### Tracking a pair

Resolve two distinct entries with `director` action `subjects`. Copy the first to `subject`, then set `subject.partner` to the second entry's `entity` and `uuid`. Keep the original numeric IDs and UUID strings together. Both entries must be available throughout tracking. If either is the player, use `hide_player:false` only with permission to film the player. Replay requires two recorded mobs that remain available.

- Set `subject.pairMode` to `both` (default with a partner) for a centered two-shot. The keyed FOV is the minimum. The camera widens to fit the pair's bounding boxes within the crop, accounting for roll. Horizontal thirds are inactive for this mode.
- Use `a_to_b` or `b_to_a` to hand tracking over during a shot. Optional `subject.passAt` is the midpoint from 0.2 to 0.8, default 0.5. The 36% blend uses the shot's own time. Camera aim, Follow translation and autofocus use the blended target. Film holds use their assigned frame count. Replay timing changes the actors independently.
- For a generated move, retain the returned `anchor` alongside the complete paired subject. Include both in the local shot or the appropriate film clip. Rebuild with a larger radius if the pair cannot fit. To return to solo, omit `partner`, `pairMode` and `passAt` together.

Verify the opening, midpoint and closing frames. The two-shot checks projected body bounds. Check extended wings, foreground obstructions and actor overlap separately.

### Subject tracking and camera takes

With camera permission, call `director` with `action: "subjects"`. Pick the intended loaded subject from the returned array and retain its `entity`, `uuid` and `anchor` together. Use the following sequence with the same `subject` object.

1. Set `mode` to `aim` (keyed positions) or `follow` (world-space displacement from the anchor). Optional `autofocus` defaults to true. Set `subject.framing` to `left`, `center` (default) or `right` for the horizontal placement in the chosen crop. Set `subject.avoid` to true to shorten the camera distance near colliding blocks every frame. The default is off. Check the full route including glides. A requested distance over 64 blocks or a remaining distance under 0.2 blocks stops this mode. Objects without collision, other entities and the edges of large subjects can still obscure the view.
2. Send `action: "move"` with `subject`, `style` (`hold`, `push`, `arc`, `orbit`, `rise`), `seconds`, `radius` and `bearing`. Use the returned `keys` and update the subject's `anchor` with the returned anchor. The default `fit: true` samples solid-block clearance and may reduce `radius`. Read back the actual radius. Check the path again after edits or subject movement.
3. Pass both `keys` and `subject` to `frame`, `play` or `export`. Use `hide_player: false` for a requested shot of the local player. An unavailable subject ends tracking. Recheck identity before attaching a new subject.
4. When authorized for live playback, `play` with `record: true` returns a take ID. After playback ends, send `action: "take"` with that ID in `take`. Use the result's `keys` without a subject to reproduce the sampled camera move. Only the most recent requested recording is retained. Stopping early invalidates that recording. This does not save or replay world state.

## 0. Connect

This branch adds Director Mode in 0.8.0-dev.14 to the Lensbridge 0.7.3 Fabric release for Minecraft 26.4 and 26.4.1. Save completed captures before quitting. After a restart, check `/health` and call `status` again before sending camera commands.

- MCP Streamable HTTP: `http://127.0.0.1:25599/mcp` with header `Authorization: Bearer <token>`. The token is in `<game dir>/config/lensbridge.json`.
- REST mirror for scripts: `POST /api/<tool>` with the JSON arguments as the body. `GET /api/` lists tools and schemas. `GET /health` needs no token.
- Results are MCP content blocks: text, plus a JPEG preview image for visual tools. Full-size files are saved on disk and their paths are in the text.
- If **Agentlink** is installed on NeoForge (`GET /health` says `"name":"agentlink"`), the same tools come through it: same names, same
  address, but the token is in `config/agentlink.json`. (On Fabric, Agentlink integration is not available yet; a Fabric client always runs its own bridge.) `list_capabilities` then shows every other mod's tools too
  (ids like `mothlight.nearby`, MCP names like `mothlight_nearby`). Lensbridge also publishes events there
  (`poll_events`, or `GET /events`): `lensbridge.video_saved` (any MP4 finished), `lensbridge.recording_started` /
  `lensbridge.recording_finished` (the player's Alt+R recorder) and `lensbridge.tripod_placed` (the player pressed Alt+T).
- Always start with **`status`**: is a world loaded, is a screen (menu) open, where is the player, what's the camera state, are shaders on.

---

## 1. Ground rules (non-negotiable)

1. **Never use the player's own view as your camera.** Don't `look`, `hold_keys` or walk the player to frame a shot. Use the **director camera** (`camera_look_at`), **tripods**, the **drone** or **camera moves**. They're detached from the player and, with stealth capture, invisible on the player's screen.
   - You *may* move the player near a location (e.g. `command tp`) only so its chunks load: cameras only see what's loaded around the player. Ask first if the person is playing. A tp starts creative flight first when the player may fly, so the jump can't drop them; the tool result says whether they are flying. Lensbridge also watches the player's position, so a teleport from a datapack function, a command block or a plugin gets the same treatment.
   - Use the player as a *subject* (e.g. drone follow) only when asked.
2. **Clean up after yourself.** Remove cameras you placed for a job (`tripod_remove {"group":"tmp"}` removes a whole name group), `stage_clear` stages, `props {"enabled":false}`.
3. **Don't leave the player stuck.** Finish every session with `exit_camera` (it returns the player to their own view and releases the director camera, hidden or shown) and then `restore` (it undoes what `scene` and `window_size` left changed: world freeze, the `advance_time` gamerule, shaders, window size / fullscreen). Time of day and weather are yours to put back. The player's own way out is Alt+Backspace (stops your capture) and `/lensbridge restore`.
   - One capture runs at a time. A second one waits up to 30 s, then fails with "Another capture is running": wait for the first, don't retry in a loop.
   - **Never send `agentlink confirm` or `agentlink cancel`** (the `command` and `chat` tools refuse them, and `screen_click` doesn't click in the chat screen). A person confirms a ban or rollback in game.
4. **Never build a scene block by block** with hundreds of `command` calls; it's slow and the person hates it. Use one `fill`, a **structure**, or a **datapack function** run by a single `/function` call (see §4).
5. **Freeze before staging** (`scene {"freeze":true}`) so nothing hatches, grows, wanders or despawns mid-shoot. Unfreeze when done (`restore` does it).
6. **Verify with your eyes and say what you actually saw.** Open the saved images; don't assume a shot worked. Report problems honestly, including your own staging mistakes.
7. **Show results to the person.** Put the image and video file paths in your reply (the host can embed them). Videos are the point when they ask for video.
8. **Respect server rules.** On a server, free cameras and tools that act as the player (`look`, `hold_keys`, `press`, `hotbar`, `chat`, `command`, `screen_click`...) may be refused: the error says why. Don't try to work around it; tell the person (an operator or the server owner can allow it; see the user guide, "Playing on servers"). Singleplayer is unrestricted.

---

## 1b. The server's own tools (staff)

On a server that runs Agentlink and Lensbridge and gives the player staff access, `server_tools` lists that
server's tools (status and lag, players and inventories, every mod's items and recipes) and the player's access;
`server_call {"tool": "...", "args": {...}}` runs one; `server_events` reads its live chat, joins, deaths and
commands. They run on the server, as the player, and are logged there under their name: only look into players
or inventories when the person asked for it. Anywhere else these tools say why they're unavailable.

## 1c. In-game requests (/agent)

When the person wants to ask from inside the game, listen: call `agent_inbox` (it waits up to `wait_seconds`) in a
loop, and answer each request with `agent_say`, a line or two in their chat. Each call returns `next_ack`: pass it as
`ack` on your next call. A request stays in the inbox until acknowledged and comes back otherwise (marked
`"delivery": 2`), so check the id before answering one twice. Each request includes the player's
position, dimension, facing and what they're looking at, so "what's this?" and "go look over there" are answerable.
To show them something, use a camera (drone_fly, camera_look_at, tripod_preview), never their own view; Esc or
Backspace returns them. If they're staff on a server with tools, use server_call (e.g. agentlink_lag,
agentlink_player) for server questions. Moderation (message, mute, kick, ban...) only when the person asks for it,
with the reason they gave; say what you did. A ban waits for them to click [Confirm] in their chat: tell them so. To show
them a player or a place, server_call agentlink_watch (spectator; agentlink_watch_stop or /agentlink back returns
them); to keep evidence, `record` while they watch, then agentlink_note with the file name. To let them keep
playing while watching someone NEAR them, `inset {"target": "<player>"}` (picture-in-picture; mode chase / front /
overhead), `inset_snapshot` saves its picture as evidence, `inset {"target": "off"}` closes it. `mode: "eyes"` is exactly what they see; `full: true`
makes the camera the person's whole screen (Esc returns them to the corner picture). To watch someone far away, first
`server_call` `agentlink.watch` with `view: "near"` (the staff member goes there, invisible), then `inset`. The inset camera
moves in front of walls, roofs and leaves on its own. `inset_snapshot` waits for a fresh picture. Captures work with
the game window in the background too, including with Dynamic FPS installed (Lensbridge keeps frames coming while it
works), and with Sodium and Iris.

## 2. Core workflow

```text
status                                   # world loaded? menu open? (close_screen if a menu is in the way)
scene  {"look":"qa"}                     # honest neutral light: shaders off, morning sun, clear, day cycle stopped
scene  {"freeze":true}                   # hold the world still
...stage the subject (one function / structure)...
tripod_place / tripod_ring               # cameras around the subject (or camera_look_at for a one-off)
tripod_thumbs {"group":"hero"}           # cheap stealth previews to check framing
tripod_shots  {"names":[...]}            # full-size stills + a contact sheet
... look at the files, fix framing (tripod_update / tripod_nudge), re-shoot ...
exit_camera ; restore                    # finish: player back on their own view, camera released; freeze,
                                         # advance_time, shaders and window put back as they were
```

Tripods belong to the world and dimension they were placed in: `tripod_list`, `tripod_all`, `tripod_thumbs`,
`tripod_shots` and `multicam` use the current one by default (`all: true` on the two lists shows every world;
`tripod_remove` with `group` / `all` takes `everywhere: true`). Names are global, so a name used in another world
is taken. A collision rejects the entire ring, placement or rename. Edit an existing camera with
`tripod_update` in its world and dimension. At the title screen the default list is empty.
Use `everywhere: true` only when the owner explicitly requests a cross-world removal.
`tripod_set_from_view` only updates an existing tripod. Output `name` arguments are reduced to letters,
digits, `_`, `.` and `-`.

---

- **The player sees what you do:** from your first tool call until you've been quiet for 15 s, their window shows a "Lensbridge is shooting, don't touch" banner, your director camera's view live, and each shot in a corner as it's taken; captures longer than ~0.6 s get a full "filming" card, and a "done" banner follows. Captures read a clean copy of the frame, so none of it appears in files. Still tell the person in chat before a long shoot. To verify what their window showed, create `<game>/lensbridge/notice-check/` (one picture per phase lands there).

## 3. Lighting and looks

- `scene {"look": ...}` presets: `qa` (shaders **off**, morning, clear: use it for checking how things really look), `noon`, `golden`, `sunset`, `blue_hour`, `night`, `dawn`, `overcast`. `{"shaders": true|false}` toggles Iris if installed.
- **Washed-out pictures** come from white or very bright backdrops, noon sun and shader fog. Measure them: mean brightness above ~200 with low contrast is too bright.
  - For QA, use mid/dark gray backdrops (`gray_concrete`) and `look: qa`.
  - For promo, use natural sets at `golden` or `night`.
- Check important visuals **twice**: shaders off (what most players see) and shaders on (what the person plays with).

---

## 4. Staging a scene (fast)

- Write a **datapack** into the world's `datapacks/` folder, then `reload` and run `function <ns>:build`. One command builds hundreds of blocks and entities instantly.
  - Data pack format for 26.4: `pack_format` 129 (`min_format` 129).
  - Functions can't use `/tick` (permission level). Send `tick freeze` as its own `command`.
- Display mobs: summon with `NoAI:1b,PersistenceRequired:1b,Invulnerable:1b,Silent:1b` and an explicit `Rotation` so they face the camera.
- **Killing then freezing leaves corpses.** Mobs killed right before `tick freeze` stay mid-death forever: red tint, tipped over, overlapping the new ones. Run your clear step, let ~3 s of normal ticks pass, *then* build and freeze.
- **Backdrops:** put a wall *behind* each row relative to its camera. Check that no wall sits between a camera and its subject; we once hid a whole item wall behind a row's backdrop.
- Blocks with timers (eggs, cocoons, crops) advance while you stage. Freeze first; for exact mid-stage visuals, set their timer fields via scoreboard math in the function.

---

## 4b. Showcase Stages (a whole mod in two calls)

For "show me everything in my mod" or listing images:

```text
scene {"look":"qa"}
stage_build {"namespace":"mymod"}                  # mobs, blocks and items from the registries, built in the sky, world frozen
stage_shoot {}                                     # a still per exhibit + contact_sheet.png + index.md in captures/showcase/mymod/
stage_shoot {"orbits":true}                        # also a 360 turntable per mob
stage_clear {}                                     # remove it, unfreeze (or stage_shoot {"clear":true})
```

- Variants that registries can't know about go in `extra`: `{kind:"mob", id:"mymod:dragon", nbt:"Color:2", label:"Blue dragon"}` (nbt without braces). Leave the generic entry out with `exclude`.
- `elevation` (default 38°): flat subjects (wings, rugs) read best at 40-55°, upright mobs at 15-25°.
- **Home scenes** for originals and variants: give an `extra` mob its own `floor` (a pad under it), `props`
  (`[{dx:1, dz:2, block:"minecraft:obsidian"}]`: dx to the right, dz behind it as the camera sees it, dy up from the
  floor), `caption` (default: the floor's name), `flying:true` (held in the air, shot from 60° above so open wings
  show) and its own `elevation`. Exhibits with a home are spaced `home_spacing` (default 14) apart so neighbours stay out
  of frame. `stage_shoot` then also writes `labelled_sheet.png`: a grid (`sheet_columns`, default 2 up to four shots,
  else 4) with each exhibit's name and caption in a bar under it. Example:
  `stage_build {"namespace":"scarablight", "include":[], "extra":[{"kind":"mob","id":"scarablight:beetle","nbt":"Species:\"obsidian_stag\"","label":"Obsidian Stag","floor":"minecraft:netherrack","caption":"Nether wastes","props":[{"dx":1,"dz":2,"block":"minecraft:obsidian"}]}]}`
- **Throwaway test world:** `test_world {}` saves and leaves the current world and creates and enters a fresh creative
  world with cheats, named "Agent test <date time>" (flat; `flat:false` for terrain). `test_world {"action":"delete"}`
  removes it again afterwards (only "Agent test ..." worlds can be deleted, never the open one; `action:"leave"` first).
- **Test skin:** `test_skin {}` draws the player with fully opaque, brightly chequered outer skin layers, to catch hats,
  hoods and backpacks that clip into the skin's outer layer; `test_skin {"on":false}` puts the real skin back.
- The stage goes just under the build limit above the player. It **refuses** to build into blocks, entities or unloaded chunks; pick other `x`/`y`/`z` rather than passing `force:true` (which clears whatever is there). A new `stage_build` replaces the previous stage; `stage_clear` also releases the chunks it forceloaded.
- Check the contact sheet, then open single shots for anything that looks off.

- **Promo aspect crops, comparison sheets, reels & shot lists (0.7+):**
  - Pass `aspect` (`"16:9"`, `"1:1"`, `"9:16"`, `"21:9"`, `"4:3"`, or `"W:H"`) to `screenshot` or `stage_shoot` for ready-to-post centre crops.
  - `compare_sheet` tiles 2–12 captured shots into a studio comparison PNG (`title`, `columns`, `aspect`, per-panel `label` + `caption`) in `captures/promo/`.
  - `reel_stitch` stitches MP4 clips with crossfades (`fade_seconds`), per-clip lower-third captions, trims (`trim_start`/`duration`), and optional `gif: true` + `max_mb` size targeting (e.g. `max_mb: 8` for Discord).
  - `shotlist_run` executes a reusable `.lensbridge-shots.json` file (or inline `steps` + `save_as`) so you can re-shoot an entire gallery after asset changes; `compare` and `reel` steps can reference earlier step outputs via `"@step_id"`.
- **Aiming & placing blocks:** `look` reports the exact block + face (and placement block) or entity the ray now hits; `press {"key":"use"}` and `hold_keys {"keys":{"use":...}}` report any block placed or changed.

## 5. Framing rules

- **Flat subjects** (wings, banners, items lying down, rugs): shoot from **above at ~45–60°**. Eye-level shots show flat planes edge-on, as thin lines.
- **Distance scales with size.** For a subject of width `w` blocks at FOV 50, start at distance ≈ `0.6 + 1.1·w`, and add more for things with tails, antennae or long parts. Check the thumbnail and back off until nothing is cropped.
- **Front-facing:** rotate mobs so they face the camera (`Rotation:[0f,0f]` faces south/+Z; place the camera south of them).
- Use `tripod_ring` for N even angles around a subject, and `tripod_nudge` (forward/right/up, yaw/pitch, fov) to fine-tune.
- Thumbnails (`tripod_thumbs`) are cheap. Iterate on framing with them, then `tripod_shots` once.
- The person can fine-tune any camera themselves: Camera Manager (`/ui`, Alt+C) → **✋ Take control**. Offer it when exact taste matters.

---

- **Keep the player out of the shot:** add `hide_player: true` to `screenshot`, `record`, `capture_orbit`, `capture_path`,
  `capture_program`, `stage_shoot`, `tripod_shots`, `tripod_thumbs` or `multicam`. Their model, held items, armour, cape,
  name tag, shadow and first-person hand are left out for that capture only and come back when it ends, even if it
  fails (or at the panic key). No need for /gamemode spectator. The person can make it the default with
  `hidePlayerInCaptures` in the config; `hide_player: false` then shows them for one capture.

## 6. Video: speed is always true (unless asked)

- `record`: **real time** from whatever view is live (director camera, drone, tripod). Late frames are repeated, never sped up. Set `timelapse_interval` **only** when a timelapse is wanted.
- `capture_orbit`, `capture_path` and `capture_program` render **frame by frame**, so camera motion is perfectly smooth. `world` controls the world during the render:
  - `sync` (default) temporarily scales the server tick rate for all players. Confirm this is appropriate on a shared server. Stay connected while the original rate is restored. Use `free` to avoid changing the clock.
  - `sync`, `frozen` and `step` send `/tick` commands, so on a server they need the same permission as `command` (the server's AI-control rule). `free` sends none.
  - `step`: frozen, then stepped 20/fps ticks per frame, for perfectly smooth moving subjects.
  - `frozen`: everything held still.
  - `free`: a deliberate timelapse look.
- `multicam` freezes and steps the shared world to synchronize the cameras.
- Live moves (`camera_orbit`, `camera_rail`, `camera_follow`, `drone_fly`...) keep running in the background. Render them with `capture_program`, or film them live with `record`.
- **Drone** for organic aerial footage: `follow` (auto aerial follow-me), `dronie`, `reveal`, `topdown`, `orbit`, `mission` (waypoints), `fpv`. **Rails and orbits** for precise, repeatable moves.
- **Multicam** = the same action from every enabled tripod, in sync, one MP4 per angle.
- **Behind-the-scenes shots:** `props {"enabled":true,"crew":["drone"]}` shows camera props (tripods as cameras on legs, the drone with spinning rotors, the current rail as markers). Only the cameras listed in `crew` see them (`director`, `drone` or tripod names), a camera never sees its own prop, and the player sees them only with `player_view`. So multicam and tripod shots stay clean while a crew drone films the rig. Turn them off afterwards.
- **Turntables of a mob:** `capture_orbit {"target":{"entity":id}, "fps":60, "frames":240, "world":"step"}`.
  - `auto_center` (on by default with an entity target) finds where the *model* really is, which is often well above or beside the entity's position, and picks a radius so it fills ~70% of the frame. Pass `radius`/`height` to override.
  - `step` at 60 fps is perfectly smooth: the world advances exactly 20/60 tick per frame with interpolated animation.
  - Swap subjects with the world **running** for a few seconds (kill + summon), then freeze. A mob killed while frozen stays as a frozen corpse and may be picked as the next target.

---

## 7. Verifying visuals (QA)

- Shoot every exhibit up close, open each image, and list **looks right / broken** with evidence.
- Contact sheets are small. Open the full-size file before calling something fine.
- Known traps:
  - **Stale frames:** fixed in 0.3.1+ (warm-up after idle, `glFinish` in stealth batches). Since 0.3.7 a capture also waits until a frame was really drawn from your camera, so a shot can't come back as the player's own view. If consecutive shots look identical when they shouldn't, compare image hashes and re-shoot.
  - **Shader switches** rebuild all terrain; `scene` now waits for that before returning. Shots taken right after a relaunch or teleport may still need a second try.
  - **Wrong colors / red tint** on mobs means dying entities (see §4).
  - **Empty shots** of blocks that "should be there" mean they hatched, despawned or were never placed. Check with `command execute if block ...`.
  - **Cropped big subjects** means the distance formula is too small for that size.
- Measure brightness and contrast when someone says "washed out". Don't argue from vibes.

---

## 8. Working with the person

- They see your cameras and thumbnails in the **Camera Manager**. Name tripods with group prefixes (`hero_`, `wm_`, `jar_`) so the panel groups them.
- If they're playing, keep `camera_preview` off (stealth) so their screen never jumps. If they want to watch, turn it on, and turn it off again afterwards.
- Hotkeys they have: Alt+C manager, Alt+D drone, Alt+T tripod, Alt+X remove a tripod, Alt+N cycle, Alt+R record, Esc exits any camera mode, Alt+Backspace stops whatever capture is running (yours included: the tool call fails with "Capture stopped by the player"; don't restart it without asking).
- Their Alt+T / Alt+D / "Save my view here" use what is on their screen; your hidden camera is never mistaken for their view. Alt+R releases a hidden camera first and records what they see.
- `hold_keys` holds at most 60 s (1200 ticks) and lets go when any screen opens.
- Ask before long or disruptive operations (resizing their window, teleporting them, changing shaders while they play).

---

## 9. File locations

| What | Where |
|---|---|
| Screenshots | `<game dir>/lensbridge/screenshots/` |
| Videos + contact sheets | `<game dir>/lensbridge/videos/` |
| Thumbnails | `<game dir>/lensbridge/thumbs/` |
| Tripods | `<game dir>/config/lensbridge/tripods.json` |
| Saved paths | `<game dir>/config/lensbridge/paths/` |
| Config + token | `<game dir>/config/lensbridge.json` |
