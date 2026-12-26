# Check Director export timing

Run this check in an offline, disposable, private singleplayer world with commands enabled. Use a separate test profile. Take the same precautions for individual loaders as for the rest of the client smoke tests. The render time in seconds is irrelevant to the tick budget.

1. Stand near a clear patch in the test garden and freeze the world with `/tick freeze`. Keep the game unpaused.
2. In sight of the camera, summon a fresh dropped item with a known starting age. For a nearby diamond, use `/summon item ~ ~1 ~ {Item:{id:"minecraft:diamond",count:1},Age:0s,PickupDelay:32767s,Tags:["lb_clock"],NoGravity:1b}`. Make sure only one item has the tag.
3. Stage a visible particle source and a moving subject. The bee test uses a function scheduled every game tick. Start the flight once per take. Clear any outstanding schedules before reusing the set.
4. Create a four-second move in Director, choose 24 fps and export the entire shot once. Verify the server is still frozen. Read `/data get entity @e[tag=lb_clock,limit=1] Age` as an integer tick count. The trailing `s` marks a short integer.
5. Compare that age with **both** counts on the corresponding `Director sync` log line. A still scene by itself cannot prove synchronization. Check that the diamond turns and particles move smoothly in the video.
6. Inspect the MP4 with `ffprobe -v error -count_frames -show_entries stream=nb_read_frames,avg_frame_rate,duration FILE.mp4`. Expect 96 frames, 24/1 fps and 4 seconds for every speed. Use a fresh item for each take.

| World speed | Expected server ticks, particle updates and item age |
| --- | ---: |
| Hold | 0 |
| ¼× | 20 |
| ½× | 40 |
| 1× | 80 |
| 2× | 160 |
| 4× | 320 |

For other lengths use `ceil(frames × 20 × speed / fps)`. The first frame samples the starting pose. At a fractional tick, the scene has stepped to the next whole tick and the renderer interpolates between poses. The final interval completes after the last image.

## Failure and recovery checks

- Repeat with a running world and confirm it runs again after export. Repeat with a nonzero aperture. Eight lens samples must not multiply the tick budget.
- Schedule a tracked mob to move out of range during export. Verify the capture stops, the incomplete video is removed, the previous freeze setting is restored and a subsequent manual shot exports successfully.
- Verify the editor retains the selected speed when reopening a draft. Old shot lists without a speed should use 1×.
- Leave and delete the disposable world. Close the test client.

The test covers tick-driven simulation in Director MP4 exports. Vanilla exempts players from ordinary freeze behavior. Independently timed shader and mod effects need separate checks.
