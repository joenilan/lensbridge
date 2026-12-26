# Lensbridge user guide

Lensbridge turns Minecraft into a little film studio. It gives you:
- cameras you can place anywhere
- a drone you can fly
- a browser page to manage your shots
- one-key video recording
- a safe local connection that an AI assistant can use to take screenshots and shoot video for you

This guide is for players. It needs no coding.

---

The installation steps cover the published 0.7.3 edition. Director Mode and the new camera supports require the 0.8 development build.

## 1. Install

### Choose Minecraft 26.4 or 26.4.1 with Fabric

The Fabric release uses Java 25. Install Fabric Loader 0.20.0 or newer and Fabric API for your exact game version. We tested Loader 0.20.1 with API 0.169.4+26.4 on 26.4 and 0.170.0+26.4.1 on 26.4.1.

- In **Prism Launcher**, **CurseForge** or **Modrinth App**, create a profile with the game version you play and select **Fabric**. Open the profile folder and find `mods`.
- In the **official launcher**, run the Fabric installer for your game version, start that profile once, then close the game and open its `mods` folder.

### Add Lensbridge

Put `lensbridge-fabric-0.7.3+mc26.4.jar` in `mods` alongside Fabric API. Remove older Lensbridge jars from that profile and leave the new jar zipped. One Fabric file covers both versions. Servers can install Lensbridge to set permissions.

The Fabric bridge now closes when Minecraft quits.

### Install ffmpeg (for video)
Stills work without it; videos need it.
- Windows: `winget install Gyan.FFmpeg` in Terminal
- macOS: `brew install ffmpeg`
- Linux: your package manager
- Restart Minecraft afterwards.

Start the game once. Lensbridge creates `config/lensbridge.json`; you don't need to edit it.

## 2. Your first five minutes

| Key | What it does |
|---|---|
| **Alt+T** | Place a camera (a "tripod") exactly where you're looking from |
| **Alt+N** | Look through your cameras one by one; keep pressing to cycle, and it ends back at you |
| **Alt+D** | Fly the drone camera |
| **Alt+R** | Start / stop recording a video |
| **Alt+C** | Open the **Camera Manager** in your web browser |
| **Alt+P** | Show or hide your cameras as props in the world |
| **Alt+X** | Remove a camera: the one you are looking through, else one placed right where you are, else the one you are looking at (nothing in the way), else the nearest one within 5 blocks. The message says which one and why |
| **Alt+Backspace** | Panic key: stops any capture or recording that is running, brings the HUD back, and returns you to your own view |
| **Esc** | Get out of any camera mode and back to your own view |

You can change every key under **Options → Controls → Key Binds → Lensbridge Camera**. They all use **Alt** so they don't clash with map and minimap mods.

**Try this:**
1. Stand somewhere with a nice view and press **Alt+T**. That's camera 1.
2. Walk to another spot, look at the same thing, and press **Alt+T** again. That's camera 2.
3. Press **Alt+N** to look through camera 1, again for camera 2, and again to come back.
4. To take one away, look at it (**Alt+P** shows where they are) or stand next to it and press **Alt+X**. `/lensbridge cameras` lists them all with a **[remove]** button each, `/lensbridge cameras remove all` clears them, and `/lensbridge cameras undo` brings back the last removal.
5. Press **Alt+C**. Your browser opens with both cameras and a little picture of what each one sees.

**Cameras belong to the world you placed them in.** Alt+N, Alt+X, `/lensbridge cameras`, the props and the Camera Manager show only the cameras of the world (or server) and dimension you are in. Cameras from before this was added have no world on record and show up everywhere, so nothing disappears. Names are still shared between worlds: a new `tripod_3` won't reuse a name that is in use somewhere else. With camera props hidden (Alt+P off), Alt+X only picks a looked-at camera within 16 blocks; with props shown, within 48.

---

**Protecting saved cameras**

Choose a unique camera name, even across worlds. If a name is taken, Lensbridge keeps the original camera and cancels the placement or rename. At the title screen the current camera list is empty.

To remove one camera with spaces in its name, use quotes, as in `/lensbridge cameras remove "wide angle"`. Use `remove "all"` for one camera named `all`. Unquoted `remove all` clears the current list.

## 3. The Camera Manager (Alt+C)

A web page on your own computer (`http://127.0.0.1:25599/ui`) where you can see and adjust every camera.

**Each camera card shows:**
- a **thumbnail** of what the camera sees
- an **on** switch: only cameras that are on are used for "Shoot enabled" and multi-angle videos
- its **position and angle numbers** (x, y, z, yaw, pitch, fov), which you can type into directly
- **nudge buttons**: fwd/back, left/right, up/down, yaw, tilt, zoom. The thumbnail updates after each nudge.
- **✋ Take control**: fly this camera yourself (see below)
- **📷 Refresh**: re-take the thumbnail
- **👁 On screen**: look through this camera in game
- **Save my view here**: put the camera exactly where your view is right now (your own eyes, or the camera or drone you are looking through)
- **✕**: delete the camera

**Delete group** (at the top, once a group is selected) removes every camera in that group in one go.

The page keeps itself up to date: a camera you place, move or remove in game (Alt+T, Alt+X) appears or disappears here within a couple of seconds. A removed camera's thumbnail is deleted with it; a camera brought back with `/lensbridge cameras undo` has no thumbnail until you click **📷 Refresh**. If a camera was removed while its card was still open, the card's buttons say so instead of bringing it back.

**At the top of the page:**
- **Group buttons:** cameras whose names start the same way (`hero_1`, `hero_2`...) form a group. Click a group to show only those, and use *Enable group* / *Disable group*.
- **Refresh thumbnails:** re-take all thumbnails in view.
- **Shoot enabled:** take a full-size picture from every enabled camera, plus one overview sheet.
- **Back to my view:** if you're looking through a camera, this returns you to your own eyes.
- **Show cameras in world** (also **Alt+P**): see your cameras as props in the world. Your shots stay clean.
- **Copy connect command:** copies the command that connects Claude Code (see section 9).
- **Help:** opens this guide.

### Taking control of a camera

The best way to get an angle exactly right:

1. Click **✋ Take control** on a camera card, then click back into the game.
2. You're now flying that camera:
   - **WASD** to move, **Space / Shift** for up and down
   - **Sprint** (Ctrl) to move faster; it's slow by default for fine adjustments
   - **Mouse** to look around
   - **Scroll wheel** to zoom (field of view)
3. Press **Enter** to save the new angle. Press **Esc** or **Backspace** to cancel and keep the old one.

The thumbnail updates on its own when you save.

---

### Director Mode

In the development build, open **Alt+C → Director Mode** while you are in a world.

1. Choose **Add current view**, or click a camera tile to append its saved position and angles. A tile uses the saved pose even for a tracking camera. **Refresh** takes new thumbnails. **Auto refresh** updates up to four cameras every five seconds while the tab is visible and idle.
2. Move and add another view. If you were flying the drone, choose **Back to my view** before previewing. Each new key adds two seconds by default. Drag a diamond or type the time. The first key stays at zero.
3. Select a key to set how the camera moves **from it to the next key**. Smooth eases both ends. Spline curves through nearby positions. Linear keeps a steady pace. Ease in and Ease out change one end. Cut holds until the next key. Duplicate a key to hold a shot longer.
4. Click the timeline to see a frame at that time. **Thirds** and **Safe area** are guides and stay out of the export. **Play in game** plays the camera move from the start in the Minecraft window. The browser monitor is a still. Playback returns to your view automatically.
5. For a focus pull, duplicate a key, set the focus in blocks to a different subject distance, then pick a wider aperture. The monitor and MP4 combine 8 or 32 lens views per frame. Start with a still scene. Movement during sampling can leave ghost images. Pinhole skips this step. Live playback shows the move without the crop or focus effect.
6. Choose the aspect, **World speed · MP4** and frame rate, then **Export MP4**. This crops the centre of the current game image, with even pixel dimensions. It needs ffmpeg and saves in the capture folder under `videos`. Use **Save video** to download a copy. Alt+Backspace in game cancels a capture.

The editor saves a local draft per world and dimension in this browser. **Save shot list** keeps a portable JSON file with coordinates, camera settings, grade and timing. Use **Open** to restore it. **New** clears the timeline and **Undo** restores edits within the session. You can use up to 128 keys, five minutes and 7,200 exported frames. Export uses the current world. It does not record or rewind events.

### Assemble a film

1. Build a camera move or add a single angle, then choose **＋ To film**. Director adds a copy of the current shot. A single key creates a two-second still. A move starts with its duration rounded to frames.
2. Choose **‹ Shot** to return to the editor. Build the next angle and add it. **Film** reopens the edit without adding a shot. Each shot can have its own tracking subject.
3. Select a shot in the list or timeline. Rename it, set its **Frames**, then use **Earlier** or **Later** to change the order. Changing the length plays the entire move faster or slower. **Copy**, **Remove** and **Undo** also work on shots.
4. To change a camera move, choose **Edit a copy**. This loads a copy into the shot editor, replacing the current working keys. Edit them, return to **Film**, select the slot and choose **Replace with current shot**. This preserves the slot’s name and length.
5. Drag the playhead or step one frame at a time. Frame numbers start at zero. If the first shot has 28 frames, F27 is its last frame and F28 begins the next shot. The monitor samples the camera against the current scene. Scrubbing does not rewind the world.
6. **Play in game** runs the edit from the start in the live world. **Export film** writes a single MP4. Frame rate, aperture, lens samples, crop and world speed come from the shot editor. Changing fps keeps the assigned frame counts, so the film duration changes. Sync uses one continuous world clock across cuts.

The film draft is saved separately in this browser for the current world and dimension. **Save film** writes a portable file. **Open film** loads it and restores the shared export settings. Subject identities stay in the local draft. To keep tracked movement in a portable edit, record the camera path first and add the recorded keys. Otherwise, reselect a subject on the destination world. Use **New film** to clear the list.

Choose **Build filmstrip** to sample your current scene at three positions along each camera move, or once for a still. Rebuild after changing the set. These small images stay in memory for this session only. A moving subject is sampled where it is now. The thumbnails cannot predict its future position.

Drag the right edge of a shot to retime it, or enter an exact **Frames** count. Select any shot after the first and choose **Transition in**. Drag the orange handle or enter the transition length in frames. This length comes out of the incoming shot, keeping the film length and world timing intact.

- **Cut** switches straight to the incoming camera.
- **Dissolve** blends the outgoing camera’s end pose with the new view. Each blended frame takes two camera renders. With Sync, both see the same instant.
- **Dip to black** and **Dip to white** pass through a solid colour between angles.
- **Camera glide** moves through the space between cameras. Check the path for walls.

Changing a transition shows its middle frame. Scrub or step to inspect the rest. **Play in game** shows glides and uses cuts for image blends. The frame monitor and MP4 show all four effects. Use Sync or Hold for precise timing. In Live mode the world can change between the two exposures.

Transitions use 2 frames up to the length of the incoming shot. Shortening a shot clamps its transition. Moving it to first place or shortening it to one frame clears the effect. Use **Undo** to bring it back.

A film supports up to 24 shots with 1–128 keys each, at most 300 seconds and 7,200 frames. An MP4 needs at least two frames. Lensbridge stops the capture if an active subject disappears.

### Record and refilm a scene

Use **Director Mode → Replay** to catch a short action once and try different camera moves. This requires a private singleplayer world, camera and control access, and permission to use `/tick`. Use a test set or a copy of your world. Recording advances the actual world at normal simulation speed, even from a frozen start. Cancelling cannot undo ticks already spent.

1. Place yourself within 32 blocks of the action. Release any active camera. Choose a frame rate, open **Replay**, set the duration and click **Record scene**. Four seconds at 24 fps gives 96 frames numbered 0 through 95. The recording can take longer than four seconds to finish.
2. Add a camera move or select a recorded mob under **Subjects**. With **Use replay** on, drag **In frame** or enter a frame number. The monitor shows the start of the move at that point. Scrub the camera timeline to advance through the action. **Reverse** starts at the opposite end and runs the actors backwards while the camera moves forwards.
3. Choose **Fit shot** to retime the current move to the remaining source frames at the recording rate, or at the current output fps when shutter blur is enabled. For example, starting at frame 51 leaves 45 frames. The monitor holds the end pose if you scrub too far. To export, fit the shot or shorten the film to stay inside the recording.
4. Use **Export MP4**. Change angles and export again, or add shots to **Film**. The whole film shares one replay timeline across cuts and dissolves. The world holds still during each preview and export, then returns to its previous running or frozen state. It can advance normally **between** captures. Disable **Use replay** to switch back to live action and in-game playback.
5. Export before leaving. Lensbridge keeps one recording in memory. **Discard**, leaving the world or reloading resources clears it. Shot and film files store the camera edit only.

A scene holds visible mobs, dropped items and projectiles, including actors outside the original camera view. Players, particles, terrain, weather, sound and shader effects are outside the recording. The current world supplies the backdrop and other actors. Aim and Follow require a recorded mob still available in the world. Use an independent camera for a subject that has disappeared.

Limits are 0.5–30 seconds, 2–720 frames, 24 distinct actors and 12,000 total poses. For a busy set, move away from extra actors or use a shorter take.

### Change the speed of the action

With **Use replay** enabled, use **Timing** to control the recorded actors independently of the camera. **As recorded** preserves the original rate and the in point. The other settings fit the action to the full duration of the shot or film. Start with at least four output frames for a moving curve.

| Timing | What happens |
|---|---|
| Freeze frame | Choose a source frame. The actors hold that pose for the entire camera move. |
| Hold & release | Ease into the chosen **Pivot**, hold it, then accelerate toward the end of the take. |
| Slow pass | Move through a small range around the pivot over the middle of the edit. |
| Boomerang | Go from the start to **Turn at**, then return to the start. |

Move **Middle** to change the fraction of the edit spent holding or passing slowly. **Reverse** swaps the direction of the action. Drag the graph to preview a moment. Horizontal distance is edit time, height is the recorded frame and the highlighted band is the middle section. The readout shows both frame numbers. The monitor updates when you release the control.

Try a seven-second orbit at 24 fps with a 96-frame replay. Choose **Hold & release**, enter 51 for the pivot and leave **Middle** at 40%. The bees in the garden example hold frame 51 from edit frame 50 through 117. You can move the camera all the way around them. Select **As recorded** to return to ordinary replay and **Fit shot**.

Timing covers the whole film across cuts and transitions. Changing the edit length scales the curve. Rebuild the filmstrip after changes to see the new samples. These settings stay with the current replay session and are omitted from saved camera files. Slow motion can repeat recorded poses. Recording at a higher frame rate gives you more samples. Time remapping has the same scope as replay, so background effects can still vary.

### Set the world speed

**Sync · 1×** gives you normal motion in private singleplayer with permission to use `/tick`. For example, four seconds at 24 fps produces 96 frames. The world and particles advance 80 ticks. Each frame uses the matching camera time and interpolated pose. Extra rendering time and the eight samples of a wide lens add no simulation ticks.

- **Slow** at ¼× or ½× lets you see a short action unfold. **Fast** at 2× or 4× speeds up the scene. Camera key times stay the same.
- **Hold still** keeps the world frozen as the camera travels. Use this for a frozen turntable.
- **Live** leaves the world clock alone. Choose this on multiplayer, LAN or without command permission. A slow render can make the scene look sped up.

Keep the game unpaused during export. Sync advances the actual world even when you start frozen. It restores the prior freeze setting when finished. The editor shows how many whole ticks the shot consumes, rounding up the final fraction. Players and effects that use their own timers, including some shaders, can move independently. Speed applies to MP4 export only. Preview, recording a path and normal gameplay keep their existing timing.

In the main Camera Manager, choose **Support** (Tripod, Dolly or Jib) and **Finish** (Studio, Polar or Field). Show the cameras with Alt+P. The dolly and jib are visual supports for fixed cameras. They do not move your shot. These session settings affect visible props only.

### Film a moving subject

1. Open **Alt+C → Director Mode → Subjects**. Refresh and choose a living subject by name, distance and entity number. The list includes up to 64 nearby subjects within 64 blocks. **My character** includes your character in the capture. Server camera permissions still apply.
2. Pick **Aim** to pan and tilt from your existing camera positions. Pick **Follow** for a travelling shot. As the subject moves, the camera path shifts by the same amount along the world axes. The path does not rotate with the subject. Watch for walls between the camera and the action.
3. Choose **Hold** for a stationary camera or constant following offset, **Push in** to get closer, **Arc** for a 120° sweep, **Orbit** for a full circle, or **Rise** to gain height. Set seconds, radius in blocks and starting angle (0° is south, 90° is west). **Build move** replaces the timeline with editable keys. **Undo** restores the previous shot.
   - **Fit to space** checks the path against solid blocks at the subject’s current position. If needed, it shortens the radius and shows the new value. If there is less than a block of space, change the angle or move to an open area. Turn it off to keep an exact radius. This check runs when you build the move. It cannot predict obstacles that a moving subject will approach later.
   - **Avoid obstacles** checks the view throughout the shot. When a solid block approaches the line from the subject to the lens, the camera moves closer and eases back as the view clears. You can use it with **Fit to space** or on its own. Switching it off restores the keyed distance.
   - **Subject position** places the subject at the center, left third or right third. Use Left when a subject travels toward the right edge. These are horizontal thirds for a level camera. Roll rotates the composition, and nearly vertical angles move it toward the center. Check the monitor with the intended crop.
4. Preview from several keys. While tracking, the subject controls yaw and pitch. **Autofocus** uses the current distance to the subject. Choose a non-pinhole aperture to see the focus effect, or use pinhole for a faster render and to avoid ghosting in Live mode. Turn autofocus off for manual focus. Select **Manual camera** to detach tracking.
5. **Record path in game** plays the shot once and samples the camera positions, angles, field of view and focus. Let it finish, then choose **Use recorded path** to replace the timeline with up to 128 independent keys. These use linear interpolation, so very fast moves and cuts can change. Undo restores live tracking. **Save shot list** keeps the resulting path for another session.

Avoidance is optional for Aim and Follow. Keep the camera within 64 blocks of the subject when enabled. The check uses block collision shapes and the center of the subject. It does not steer around other animals, protect every edge of the picture or guarantee clearance during a glide between cameras. Open space is still needed around the subject. A view closer than 0.2 blocks after adjustment stops tracking. The keys stay unchanged. Record a take to keep the camera’s adjustments in a portable shot.

A take records the camera only. The game world, entities and their actions keep running. Choose Sync for a tracked MP4 to keep moving subjects on the video timeline. A recorded path can be used even after the subject leaves, though the action in the scene will differ.

The browser draft remembers the local subject binding. Portable JSON keeps keys and colour settings and omits local subject identities. If the subject disappears, dies or moves out of range, live tracking stops. Refresh and reselect it, or switch to Manual camera. The last completed take is available in the editor until you close Director Mode or record another.

### Recover a shot or export

Shot and Film each have their own Undo. Changing shared output settings in one panel and then undoing an older camera or clip edit in the other keeps those newer settings. Automatic effect placement stays within the coordinate limits of a saved shot. Save the shot or film file for a portable copy.

If encoding stalls, press **Alt+Backspace** in the game to cancel. Lensbridge checks for cancellation even while sending frames or finishing the file. An encoder that blocks an input write or flush for 30 seconds stops the export. Final processing after all frames are sent has a separate five-minute limit. Director drops the incomplete MP4. Check disk space and your ffmpeg setup before retrying.

### Stage world effects

Open **Sky & FX → Effects** in a private singleplayer Overworld. Set the depth in blocks after adding an effect and use **Place ahead of first key** to center it on the first camera key’s line of sight. This uses the stored camera direction before live tracking. For a film it uses the opening shot. Adjust X, Base Y and Z for precise placement. Each effect stays in the same part of the world when you move the camera.

- **Pollen** drifts down. **Embers** rise and cool. **Fireflies** wander and pulse.
- **Mist** forms shallow patches. **Shafts** paint slanted beams. Both use translucent geometry. Beams do not cast light, trace paths from the sun or create shadows.
- **Radius** spreads the sources around the center. **Height** controls vertical extent. Allow extra space for drift and glow. Keep the entire effect behind the subject to leave its face clear. Solid walls and opaque actors hide geometry behind them. Transparent materials and shader packs can change the result.
- **Strength** controls opacity. **Speed** scales motion, with zero holding the pattern still. **Seed** chooses a repeatable arrangement.
- Set **Start %** and **End %** across the whole shot or film. The gold bar shows that interval. Interior boundaries fade in or out. Try shafts and pollen from 0–63%, then fireflies from 38–100%.

Scrub to preview. **Bypass** hides all effects for comparison until you show them again or close the editor. **Apply** keeps the stack even if the preview is bypassed. Remove a selected effect to delete it. **Cancel** discards pending edits to both tabs. Shot and film files keep up to eight effects, including their world coordinates.

Effects run on film time during previews and exports. A held replay frame can have moving fireflies. Slowing a replay does not slow effects, so set their speed separately. Live playback skips effects. These are visual cues only, with no entities, world lighting changes or gameplay particles added.

### Direct the sky

In a private singleplayer Overworld, set up a camera move, then open **Sky & FX**. For a sunset behind your subject, face west and select **Amber hour**. For a sunrise, face east and try **First light**. **Passing rain** moves from a clear sky through a shower and back. **Blue hour** fades into night.

1. Select a diamond to see a rendered still. Set the time of day, precipitation, mist and skylight at that key. Lanterns and other block lights keep their own brightness.
2. Scrub and choose **Add key** to start from the current mix. The first key sits at zero. **Smooth** eases into the next key, **Linear** keeps a steady rate and **Hold** switches on the next key. To cross a full day, add intermediate keys less than twelve hours apart.
3. Choose **Apply** to keep the change or **Cancel** to discard it. **Use world** followed by **Apply** removes the track. Undo restores the previous edit.

Sky, aspect and frame rate are shared across the shot editor and film. One sky runs across all cuts and dissolves. Clip lengths can change while sky keys keep their percentage positions. Save the shot list or film to carry the track with the file. Older files use the world sky.

The sky follows output time, even during a replay hold or reverse. Use **Hold still** for world speed to leave simulation stationary during an export. **Play in game** uses the actual sky. The staged sky affects frame previews and exports only. It cannot water crops, spawn lightning or set the server clock. Staged precipitation appears even in a dry biome, with snow where the game chooses snow. Shader packs can replace sky, fog and lighting effects. In our test, Complementary Reimagined r5.9.3 showed the sunset clearly but responded much less to mist and skylight than the vanilla renderer.

### Pull focus and expose motion

To direct attention without moving the camera between actors, place one actor nearer the lens than the other. Put both in view and leave space between their silhouettes.

1. In **Subjects**, pick A and B. Choose **Focus A → B** or **Focus B → A**. Both remain framed. The editor enables autofocus and opens a pinhole lens to **Medium**.
2. Set **Pull at** to the midpoint of the change, between 20% and 80% of the shot. The shaded band spans 36% of its length. The camera can keep moving, even if the recording holds a single pose. Actors at the same depth will look equally sharp.
3. Under **Sequence**, start with **Medium** and **8 · Quick**. Wide apertures can give distant edges multiple outlines. Select **32 · Fine** for smoother defocus at four times as many views. Narrow the aperture to reduce the spread. **Pinhole** keeps both actors sharp. Verify a frame before a long export.

For wing motion, open **Replay** and check **60 fps for motion blur** before recording. Record up to 12 seconds at this rate. Set the output frame rate to **20**, enable **Use replay** and choose a **Shutter** angle. **180°** exposes half a frame interval. **360°** exposes all 50 ms at 20 fps, which covers three poses at 60 fps. The readout shows the exposure and number of views. Use **Off** for the ordinary single instant. **Fit shot** preserves the output rate while the shutter is enabled.

The shutter samples existing poses. Slow recordings or short exposures may give only one pose. A fast wing can show several distinct edges. A frozen pose still allows blur from a moving camera. The effect does not animate the scenery. The shutter setting follows the current replay session and resets on reopening the editor. Lens sample count travels with saved shots and films. Both effects are visible in the monitor and export. In-game playback shows the camera path.

### Grade a shot

In Director Mode, choose a frame and open **Colour** above the monitor. Drag across the picture to reveal the original on the left. **Original**, **Split** and **Graded** change how much of the picture you see. The thumbnail row replaces all seven settings with a starting look.

| Look | Use it for |
| --- | --- |
| Honey | Warm lanterns and gold highlights |
| Lagoon | Teal shadows against warm subjects |
| Dusk | Cool, dark edges |
| Petal | Soft contrast and lifted shadows |
| Silver | High-contrast black and white |

Adjust exposure in stops, then contrast, warmth and saturation. Positive **Split tone** cools shadows and warms highlights. Negative values reverse that balance. **Fade** lifts blacks and **Vignette** darkens the corners. The graph shows brightness across the entire graded image. Orange bars mark the extremes.

The lab uses one captured JPEG while you adjust the sliders. **Apply** requests a fresh frame graded before compression. A moving scene can change between captures. Use scene replay to keep a recorded pose. **Cancel** leaves the grade alone. To clear it, choose **Reset** and **Apply**. **Undo** restores the previous edit.

Add the shot to a film or use **Edit a copy** and **Replace** to change an existing clip. Each shot carries its own grade through saves, exports and dissolves. Glides ease the controls between looks. **Play in game** keeps the usual game colours. No player or shader settings change.

### Film two subjects

In **Director Mode → Subjects**, choose **A** first, then a different actor for **B**. Use the distance and entity number to distinguish two actors with the same name. Choose **Solo** in the second list to go back to one subject. Selecting a new A clears B.

- **Two-shot** aims at the midpoint. The field of view in the camera keys sets the tightest framing. The lens widens as needed to fit both actors' bounding boxes within the inner 80% of the selected crop. A portrait crop often needs a wider lens. Horizontal thirds are suspended while both actors share the frame.
- **A → B** and **B → A** start on one subject and end on the other. Set **Handoff** between 20% and 80% to choose the midpoint of the change. The shaded band spans 36% of the shot. Drag the slider to line up the change with the crossing. On release, the monitor previews the midpoint.
- **Aim** keeps the path in place and turns the camera. **Follow** moves the path with the current target. Autofocus follows that target too. Rebuild a move after changing the pair if you want its starting position recalculated.

Try a recorded crossing with a four-second **Hold** move, **Follow**, **A → B** and a 50% handoff. The camera arrives with A and leaves with B. Switch to **Two-shot** to see both paths together. In a film each handoff uses that shot's duration, even for a one-key hold. Replay can pause or reverse the actors while the handoff continues in edit time.

Keep both subjects available throughout the shot. Replay needs two recorded mobs that still exist in the current world. Players are available only for live tracking. Local drafts, undo and the film editor keep the two bindings. Portable camera files omit both.

If the camera intersects a subject, looks past it or needs more than 150° of view, back up or change the angle. Avoidance checks the path to the current aim point. A wall or the other actor can still obscure a subject. Wings and other details can extend beyond the game's bounding box.

## 4. The drone (Alt+D)

Press **Alt+D** and your view lifts off as a camera drone. Your character stays where it is.

- **WASD** to fly, **Space / Shift** to go up and down, **Sprint** for speed
- **Mouse** to turn and tilt the camera
- **Alt+D** or **Esc** to land and return to your own view

While flying, you can press **Alt+R** to record, or **Alt+T** to drop a camera at the drone's position.

---

## 5. Recording video (Alt+R)

- Press **Alt+R** to start and **Alt+R** to stop. A **● REC** line with the running time shows at the top left while it records.
- The video shows what you see, HUD included. For a clean video press **F1** (hide HUD) before Alt+R; the REC line is then hidden too, and the chat message at the end tells you where the video went.
- If the last recording is still being saved, Alt+R says so; try again a moment later. If a recording fails, chat says why in red.
- Videos are real time: 10 seconds of game is a 10-second video.
- Videos land in your instance folder under **`lensbridge/videos/`**. Screenshots go in `lensbridge/screenshots/`.
- Recording works from your own view, the drone, or any camera you're looking through.

---

## 6. Seeing your cameras in the world

Lensbridge can show your cameras as little props: each tripod as a camera on legs, the drone with spinning rotors. They exist only on your computer; servers and other players never see them. Your own shots stay clean: a camera never films the props unless you (or your assistant) make it a "crew" camera for behind-the-scenes footage. Press **Alt+P** (or **Show cameras in world** in the Camera Manager) to see them yourself. With Jade installed, looking at one shows its name (for example *Lensbridge camera: hero_1*).

## 7. For modmakers: Showcase Stages & promo workflows

Ask your assistant to "make a showcase of my mod". Lensbridge reads your mod's mobs (including modded creatures registered as `MISC`), blocks and items, builds a clean stage for them high in the sky (held still, on a grey backdrop), photographs every one (auto-framing even tiny insects and keeping distant exhibits in range), and saves the pictures, a contact sheet, a labelled sheet and an index page in `lensbridge/showcase/<your mod>/`. It can also make a 360° turntable of every mob. Needs cheats (or op on a server). The stage is built just under the sky limit and never on top of anything: if the space isn't empty, it stops and says so. When you're done, ask it to clear the stage; that removes it cleanly.

For promo pages and update announcements, your assistant can also crop shots to social/store aspect ratios (`16:9`, `1:1`, `9:16`, `21:9`), assemble side-by-side labelled comparison cards (`lensbridge/promo/`), stitch clips into a captioned highlight reel with crossfades and size-targeted GIFs, and save reusable shot lists (`lensbridge/shotlists/`) to re-shoot your gallery after texture or model updates.

## 8. Getting out of anything

**Press Esc.** In any camera mode (taking control, drone, looking through a camera), Esc takes you back to your own view instead of opening the pause menu. **Backspace** works too, and so does the **Back to my view** button in the Camera Manager.

---

## 9. Letting an AI assistant help

Lensbridge can be connected to an AI assistant such as Claude (it speaks "MCP"). The assistant can:
- take screenshots of the game to check how things look
- set up cameras, lighting and scenes
- record orbits, camera moves, drone shots and multi-angle videos
- adjust cameras in the Camera Manager with you

You see the same cameras in the Camera Manager, and you can take control of any of them to fine-tune the angle.

**Privacy and safety:**
- Lensbridge only listens on your own computer (`127.0.0.1`); nothing on the internet can reach it.
- Every request needs the secret **token** in `config/lensbridge.json`. Delete that file to get a new token.
- If you also installed **Agentlink** (a bridge other mods can plug into), Agentlink carries the connection instead and the
  token is in `config/agentlink.json`. The first time, it copies your Lensbridge token, so nothing needs reconnecting.
- Screenshots only ever contain the **game's** picture, never your desktop or other windows.
- The assistant's cameras are invisible to you by default. They render behind the scenes, so your screen doesn't jump around. If you *want* to watch, the assistant can turn on preview.
- When the assistant teleports you for a shot, it puts you in **creative flight** first (if you're allowed to fly), so you don't fall. Double-tap jump to land. The same guard catches a datapack or command block that moves you while Lensbridge is running.

Once connected, the assistant reads Lensbridge's own guide by itself (the `guide` tool), so you can just tell it what you want: "set up three cameras around my build", "orbit the dragon at sunset", "show me how my new mob looks".

The guides are also inside the mod: open the Camera Manager (Alt+C) and click **Help**, or go to `http://127.0.0.1:25599/docs`.

### Your secret key (token)

The first time it runs, Lensbridge makes a long random password called a **token** and saves it in `config/lensbridge.json` in your instance folder. Only programs that have it can use the connection, so another app or web page on your PC can't take over your game. Nothing on the internet can reach the connection at all.

- You only need it once, when you connect an assistant.
- Don't share it (or screenshots of the connect command).
- To make a new one, close Minecraft and delete `config/lensbridge.json`; a new token is created on the next start. Assistants you connected before will need the new one.

### Ask from inside the game: `/agent`

Tell your AI "listen for /agent". Then type **`/agent <anything>`** in game, for example `/agent what's this block?`
or `/agent why is it lagging here?`. Your AI gets the request with where you are and what you're looking at, and
answers in your chat as **[AI]**. `/agent` on its own shows whether your AI is listening. Requests go from your game
straight to your AI and never to the server; answers show on your screen only. If the AI takes over a camera to
show you something, **Esc** or **Backspace** puts you back in your own view. A request stays in the inbox until
your AI has confirmed it received it, so one sent while the AI was between two checks is not lost.

### When something is stuck: Alt+Backspace and `/lensbridge restore`

- **Alt+Backspace** (panic key) stops any capture, render or recording that is running, shows the HUD again, lets go
  of keys an AI was holding, and puts you back in your own view.
- **`/lensbridge restore`** undoes what a shoot left changed: it unfreezes the world if Lensbridge froze it, puts the
  day cycle (`advance_time`) and shaders back as they were, and returns the window to its old size or fullscreen. Your
  AI can do the same with its `restore` tool. Time of day and weather are not put back.
- Leaving a world, respawning or changing dimension returns you to your own view and lets go of held keys; leaving a
  world also stops a recording and closes the inset.
- An AI can never confirm an Agentlink action for you: `/agentlink confirm` and `/agentlink cancel` are refused when
  an AI tries to send them, and it cannot click in your chat. You click Confirm yourself.

### Keep an eye on someone: `/lensbridge inset <player>`

> **26.4 edition:** the inset is not available yet. It is in the 1.21.11 edition. The command and the AI tools answer
> with that explanation. Everything else in this guide applies.

A small live picture of another player (or a named mob, or the nearest mob of a type such as `villager`) appears
in the corner of your screen, following them, while you keep playing your own view.

| Command | What it does |
|---|---|
| `/lensbridge inset <player>` | Corner picture from behind them (the chase view) |
| `/lensbridge inset <player> front` / `overhead` / `eyes` | Their face, from above, or exactly what they see |
| `/lensbridge inset full` | That camera becomes your whole screen. **Esc** (or `/lensbridge inset small`) goes back to the corner picture |
| `/lensbridge inset <player> eyes full` | Start straight in full view, through their eyes |
| `/lensbridge inset off` | Close it |

- They have to be near you: your game only has players and terrain within your view distance. For someone far
  away, staff on a server with Agentlink run `/agentlink watch <player> near` first (you go there, invisible), or
  `/agentlink watch <player>` to see through their eyes from the server's side.
- The picture is smooth (30 a second). Each picture is one hidden extra frame, so your own view shows that many
  fewer while the corner picture is open. Full view has no such cost.
- The camera never sits inside a wall, a roof or leaves. If straight behind them is blocked it goes to the side;
  in a space too tight for any camera (a one-block tunnel) it looks through their eyes.
- Somewhere dark (a cave, at night), the watching camera is lit as with night vision. Your own view isn't changed.
  Shader packs that do their own lighting ignore this.
- It follows the free-camera rules above and pauses while Lensbridge records (full view doesn't: you can record it).

### Connect your AI

In game, type **`/lensbridge connect`** and click the button for your app:

- **[Claude Code]**: paste into a terminal and press Enter.
- **[Claude Desktop]**: paste into Settings → Developer → Edit Config, then restart Claude (needs Node.js).
- **[Cursor, VS Code, other apps]**: paste into the app's MCP settings.

You do this once; it keeps working in singleplayer and on every server. (The Camera Manager, **Alt+C**, also has a
**Copy connect command** button for Claude Code.) The token is only inside the buttons, never in the chat text, so
it doesn't end up in logs or screenshots.

Other assistants that support MCP over HTTP: connect to `http://127.0.0.1:25599/mcp` with the header `Authorization: Bearer <token>`. To find the token yourself, open `config/lensbridge.json` in a text editor (Prism: right-click the instance → Folder → `config`) and copy the value after `"token":`, without the quotes.

## 10. Playing on servers

An assistant using synchronized frame-by-frame capture can slow the world for everyone. Lensbridge asks the server to restore the previous tick rate after export, including when the encoder fails. Stay connected until the export ends. Ask for `world=free` to keep the server clock unchanged during a shot. Moving subjects may look sped up in the video.

Lensbridge keeps to a server's rules by default, because two of its features would be unfair in multiplayer:

- **Free cameras** (the drone, looking through your cameras, AI director shots) can see through walls.
- **Letting an AI act for you** (moving, looking, pressing keys, clicking menus, chatting, running commands) is a bot, as far as most servers are concerned.

Lensbridge is a client mod, so a server can't stop what it draws locally; the parts that touch the world (commands,
chat, input) go through the server and its normal permissions. That's the same position as freecam, minimap or replay
mods: some servers allow them, some ban them, and owners enforce that with a mod list or anti-cheat. Lensbridge's own
defaults are the conservative part — op-only on servers — and a server that installs Lensbridge can set the rules
explicitly and write down who used them.

| Where you are | Free cameras | AI acting for you |
|---|---|---|
| Singleplayer, or hosting a LAN world | Yes | Yes |
| A server without Lensbridge | If you're an operator, or in spectator mode | If you're an operator |
| A server with Lensbridge installed | Whatever the server owner set | Whatever the server owner set |

Screenshots of your own view, recording what you see, placing cameras and the Camera Manager work everywhere. If you lose permission while using a camera (say an operator removes your op status), you're put back in your own view.

### For server owners

On Fabric, put `lensbridge-fabric-<version>+mc26.4.jar` and Fabric API in the server's `mods` folder (NeoForge servers use the NeoForge jar). Players without Lensbridge can still join. After the first start, edit `config/lensbridge-server.toml`:

```toml
freeCameras = "OPS"   # OPS (operators and spectators), EVERYONE or NOBODY
aiControl = "OPS"     # OPS, EVERYONE or NOBODY
```

These defaults are deliberate. Lensbridge is for mod authors, cinematic shoots and server staff - not for ordinary
players on a public server. Leave both at `OPS` there; use `EVERYONE` only on a private or creative server where every
player is trusted (ordinary players otherwise get neither free cameras nor AI control). A permission mod such as
**LuckPerms** can allow or deny it per player or group with the nodes `lensbridge.free_cameras` and
`lensbridge.ai_control`. Commands an AI runs still need their normal permissions either way. Changes apply within a few
seconds, without a restart.

### Your server's tools for your staff's AI

With **Agentlink** on the server too, staff can ask their own AI about the server: health and lag, who's online
and what they carry, any installed mod's items and recipes, and live chat, joins, deaths and commands. Staff
need only Lensbridge on their own PC, connected to their AI as usual. The calls travel over their game
connection, so you don't open a port or hand out a token. Their AI uses `server_tools`, `server_call` and
`server_events`. Staff set up once with `/lensbridge connect` (see §9); `/agentlink connect` on the server points
players there too.

```toml
serverAgent = "OPS"          # who: OPS, EVERYONE or NOBODY
serverAgentLevel = "READ"    # what: READ (look only), MODERATE (message, broadcast, mute, kick, whitelist),
                             #       ADMIN (also ban and unban)
```

With a permission mod, the string node `lensbridge.server_agent` gives a player `none`, `read`, `moderate` or
`admin` (on Fabric, where permission nodes are boolean, use `lensbridge.server_agent.read`, `.moderate` or `.admin`).
**On Fabric the server-tools relay needs Agentlink, which has no Fabric build yet**, so `server_tools` /
`server_call` are not available there; server rules, free cameras and AI control work as above. A ban never happens on the AI's word alone: the staff member gets **[Confirm]** / **[Cancel]** buttons in
their chat. Kicks, bans and whitelist changes run the normal commands, so ops see the usual notices. The server checks every call and writes it to `agentlink/audit.log` under the staff member's name.
Changes apply within a few seconds.

## 11. Troubleshooting

| Problem | Fix |
|---|---|
| A hotkey does nothing | Check Options → Controls → Key Binds for a clash, and make sure you're holding **Alt**. (On Fabric the key bind shows the plain key; Lensbridge only triggers it while Alt is held.) |
| Alt+C doesn't open a browser | Open `http://127.0.0.1:25599/ui` yourself and add `#<token>` from `config/lensbridge.json` to the end of the address. |
| Alt+C or `/lensbridge connect` says the connection couldn't start | Another program (or a second Minecraft) is using the port, the connection is turned off, or Agentlink isn't listening. The message says which. For a port clash, change `port` in `config/lensbridge.json` and restart the game. |
| The HUD is gone, the screen is frozen or I'm in a camera I didn't ask for | Press **Alt+Backspace**. |
| The world is still frozen, time stands still, shaders are off or the window is a strange size after an AI shoot | Type `/lensbridge restore`. |
| A camera I placed is missing | Cameras show only in the world and dimension they were placed in. `/lensbridge cameras` says how many are elsewhere. |
| The Camera Manager says "unauthorized" | Open it with **Alt+C** (it adds the token for you). |
| I'm stuck looking through a camera | Press **Esc**. |
| Videos aren't created, only pictures | Install **ffmpeg** (see Install), or set its full path in `config/lensbridge.json` (`"ffmpeg": "C:/ffmpeg/bin/ffmpeg.exe"`). |
| A camera shows the wrong place or empty sky | Cameras only see the world near you (your render distance). Walk or fly closer to the area. |
| Thumbnails look washed out or too bright | That's the scene's lighting (bright sky, white blocks, noon sun, shader fog). Try darker blocks behind the subject, or evening light. |
| Captures were stale or the view flashed while the game was in the background (Dynamic FPS installed) | Fixed: while Lensbridge captures, records or shows an inset, it asks Dynamic FPS to keep drawing frames. The rest of the time Dynamic FPS saves power as usual. |
| The game pauses when I click away | Lensbridge stops that by default (`keepRunningUnfocused`). Make sure it's `true` in the config. |

---

## 12. Config file (`config/lensbridge.json`)

| Setting | Default | Meaning |
|---|---|---|
| `enabled` | `true` | Turn the local connection on or off |
| `port` | `25599` | Port of the local connection and the Camera Manager |
| `token` | random | Secret key; delete it to generate a new one |
| `host` | `127.0.0.1` | Leave it. Any other address opens the connection to your network; the log warns when it isn't this computer only |
| `captureDir` | `lensbridge` | Folder for screenshots and videos |
| `keepRunningUnfocused` | `true` | Don't pause or slow down when the window isn't focused |
| `stealthCapture` | `true` | Assistant cameras render behind the scenes (your screen doesn't change) |
| `captureNotice` | `true` | While an AI works with Lensbridge, your window tells you: a red "Lensbridge is shooting: please don't touch the game" banner across the top with what it's doing and how many shots so far, every shot shown in the bottom right corner as it's taken, a full "Lensbridge is filming" card with the latest frame during longer captures, and "done shooting, you can play" at the end. Only you see it: it is never in the pictures or videos. Your own Alt+R recordings don't show it. To check what your window showed, create the folder `lensbridge/notice-check` in your game folder. |
| `showCameraView` | `true` | While an AI works with its own camera, your window shows that camera's view live (what is being filmed) instead of your character standing still. |
| `hidePlayerInCaptures` | `false` | Leave your own character out of screenshots, recordings and renders made by the AI tools. A single capture can say otherwise with `hide_player`. |
| `ffmpeg` | `ffmpeg` | Path to ffmpeg for video |
| `previewMaxEdge` | `1280` | Size of the small previews sent to an assistant |

If `config/lensbridge.json` is empty or unreadable, Lensbridge starts with the defaults (and a new token) and keeps the old file as `lensbridge.json.broken`. The camera list (`config/lensbridge/tripods.json`) is treated the same way: unreadable cameras are skipped, the rest are kept, and the damaged file is copied to `tripods.json.broken-<time>` first.
