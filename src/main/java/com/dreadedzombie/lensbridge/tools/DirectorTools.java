package com.dreadedzombie.lensbridge.tools;

import com.dreadedzombie.lensbridge.Capture;
import com.dreadedzombie.lensbridge.DirectorCamera;
import com.dreadedzombie.lensbridge.Game;
import com.dreadedzombie.lensbridge.Policy;
import com.dreadedzombie.lensbridge.Stealth;
import com.dreadedzombie.lensbridge.VideoStream;
import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import com.dreadedzombie.lensbridge.cinema.DirectorTake;
import com.dreadedzombie.lensbridge.cinema.SubjectTrack;
import com.dreadedzombie.lensbridge.cinema.Tripods;
import com.dreadedzombie.lensbridge.mcp.BridgeServer;
import com.dreadedzombie.lensbridge.mcp.Tool;
import com.dreadedzombie.lensbridge.mcp.Tool.Args;
import com.dreadedzombie.lensbridge.mcp.Tool.Result;
import com.dreadedzombie.lensbridge.cinema.ColorGrade;
import com.dreadedzombie.lensbridge.cinema.Exposure;
import com.dreadedzombie.lensbridge.cinema.Atmosphere;
import com.dreadedzombie.lensbridge.cinema.Effects;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.UUID;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.Vec3;

/** Editor operations. No /tick commands, window resizes, user settings or persistent preview files. */
final class DirectorTools {
    // Only the most recent requested recording survives. Never retain a world or an entity here.
    private static @org.jspecify.annotations.Nullable DirectorTake latest;


    static void register(BridgeServer server) {
        server.register(new Tool("director", "Director Mode. Read the visible pose, monitor a frame, play in game, stop playback or export an MP4. "
                + "Export synchronizes private singleplayer worlds with /tick permission by default. The monitor and export support lens sampling. Stop playback before editing.",
                new Tool.Schema().req("action","string","view | subjects | move | frame | play | stop | take | export | record_scene | scene_info | discard_scene")
                        .prop("replay","string","Scene ID from record_scene or scene_info. Use with frame, export or discard_scene. Refilm recorded nearby mobs, items and projectiles on current scenery. No players, particles, blocks or audio. Private singleplayer with /tick only.")
                        .prop("timeMap","array","With replay on frame/export, replace inFrame and reverse with 1–64 {at,source,ease?} points. Output frames at fps start at 0 and strictly increase. Source frame numbers may hold or reverse. Outgoing ease: linear (default), in, out, smooth. Holds last point across the film.")
                        .prop("inFrame","integer","First source frame for replay, default 0 or the last frame if reverse")
                        .prop("reverse","boolean","Read the replay backwards as camera time advances")
                        .prop("subject","object","Optional partner {entity,uuid} from subjects. pairMode both widens to fit both, a_to_b or b_to_a hands tracking across at passAt (0.2–0.8 of the shot, default 0.5). rack_a_to_b or rack_b_to_a keeps both framed and pulls focus at passAt. Use autofocus and a nonzero aperture. Both subjects must stay available. From subjects: entity, uuid, mode (aim or follow), anchor [x,y,z] for follow, autofocus (default true), avoid (dynamic block clearance, default false, up to 64 blocks), framing (left, center or right, default center). Use hide_player=false for yourself.")
                        .prop("style","string","Move preset: orbit, arc, rise, push or hold. Returns keys and a new subject anchor.")
                        .prop("seconds","number","Move or record_scene duration in seconds, 0.5–30, default 4. Recording advances the world at 1x, up to 720 frames and 24 actors within 32 blocks.")
                        .prop("radius","number","Move distance 1–32 blocks, default 5")
                        .prop("fit","boolean","Check solid blocks when planning a move. Shorten radius if needed (default true). Returns the radius used.")
                        .prop("bearing","number","Starting yaw from subject to camera, default 0 (+Z)")
                        .prop("record","boolean","Play and sample the live camera into editable keys. Returns a take ID.")
                        .prop("take","string","ID returned by play with record. Retrieve after playback with action take. Camera only, no world replay.")
                        .prop("grade","object","Shot colour for frame and export. For films put grade inside each shot. All numeric, default 0. exposure -2..2 stops, contrast/warmth/saturation/split -100..100, fade/vignette 0..100. Positive split gives teal shadows and gold highlights. Live play stays ungraded.")
                        .prop("shots","array","Film edit instead of keys: 1–24 objects with keys, integer frames, optional name, subject and grade. After shot one, optional transition {type: dissolve|black|white|glide, frames: 2..shot length}. Omit for cuts. Frame and export composite at one fps and clock. Live play only animates glide. At most 7200 frames and 300 seconds. Use for frame, play or export.")
                        .prop("keys","array","1–128 keys with time in seconds from 0, x/y/z, yaw/pitch/roll, fov, focus in blocks and outgoing ease (smooth, spline, linear, in, out, cut)")
                        .prop("time","number","Playhead in seconds for frame")
                        .prop("aspect","string","native | 16:9 | 2.39:1 | 4:3 | 1:1 | 9:16")
                        .prop("effects","array","Optional 1–8 world-space effects for frame/export in a private singleplayer Overworld. Each needs kind (pollen, fireflies, embers, shafts or mist) and x,y,z base. Optional radius and height 0.1–16 blocks (3), strength 0–1 (1), rate 0–4 (1), integer seed 0–65535 (1), from/to 0–1 of output duration (0/1).")
                        .prop("atmosphere","array","Optional global sky track for frame/export in a private singleplayer Overworld. 1–24 keys {at,day,rain?,fog?,light?,ease?}. Positions start at 0 and strictly increase through 1 across the shot or film. Day ticks 0–23999, shortest arc. Rain and fog 0–1, light 0.2–1.5. Ease smooth, linear or hold. Visual only. Shader packs may replace effects.")
                        .prop("shutter","number","Replay only, frame/export. 0–360 degrees, default 0. Four time samples per frame or lensSamples joint samples with aperture. Opens at the output timestamp. Use a high recording fps for moving actors.")
                        .prop("lensSamples","integer","Views per open aperture, 8 (default) or 32 for smoother defocus. Ignored at pinhole.")
                        .prop("aperture","number","Lens radius in blocks, 0–0.25. Use replay or frozen scenes for multi-view stills.")
                        .prop("speed","number","Export world speed relative to the camera: 1 (default), 0.25, 0.5, 2, 4 or 0 (hold). Private singleplayer with /tick only. -1 = Live, no clock control.")
                        .prop("fps","integer","1–60 for export, maximum 7200 frames")
                        .prop("name","string","Export file prefix").build(), DirectorTools::call));
    }

    private static Result call(Args a) {
        String action = a.str("action");
        if (a.has("timeMap") && (!a.has("replay") || (!action.equals("frame") && !action.equals("export"))
                || a.has("reverse") || a.has("inFrame")))
            throw new IllegalArgumentException("Use timeMap with replay on frame or export, without inFrame or reverse.");
        if (action.equals("scene_info")) return Game.call(() -> Result.text(SceneReplay.status().toString()));
        if (action.equals("discard_scene")) return Game.call(() -> {
            SceneReplay.discard(a.str("replay"));
            return Result.text("Replay cleared");
        });
        if (a.has("replay") && !action.equals("frame") && !action.equals("export"))
            throw new IllegalArgumentException("Use replay with frame or export");
        if (!a.has("replay") && (a.has("inFrame") || a.has("reverse")))
            throw new IllegalArgumentException("Choose a replay first");
        if (action.equals("record_scene")) {
            int rate = a.i("fps",24);
            if (a.num("fps",24) != rate) throw new IllegalArgumentException("Use a whole frame rate");
            return Result.text(SceneReplay.record(rate, a.num("seconds",4)).toString());
        }
        if (action.equals("stop")) {
            return Game.call(() -> {
                if (DirectorCamera.program instanceof DirectorSequence && DirectorCamera.manualTime == null) DirectorCamera.release();
                return Result.text("Playback stopped");
            });
        }
        if (action.equals("view")) {
            return Game.call(() -> {
                var player = Game.mc().player;
                if (player == null) throw new IllegalStateException("Join a world first");
                boolean on = DirectorCamera.onScreen();
                Vec3 p = on ? DirectorCamera.pos : player.getEyePosition();
                JsonObject k = new JsonObject();
                k.addProperty("x",p.x);
                k.addProperty("y",p.y);
                k.addProperty("z",p.z);
                k.addProperty("yaw",on ? DirectorCamera.yaw : player.getYRot());
                k.addProperty("pitch",on ? DirectorCamera.pitch : player.getXRot());
                k.addProperty("roll",on ? DirectorCamera.roll : 0);
                k.addProperty("fov",on && DirectorCamera.fov > 0 ? DirectorCamera.fov : Game.mc().options.fov().get());
                k.addProperty("world", Tripods.currentWorld());
                k.addProperty("dimension", Tripods.currentDim());
                return Result.text(k.toString());
            });
        }
        if (action.equals("subjects") || action.equals("move") || action.equals("take")) {
            return Game.call(() -> {
                Policy.requireCameras();
                if (action.equals("subjects")) return Result.text(SubjectTrack.subjects().toString());
                if (action.equals("take")) {
                    if (latest == null || !latest.id.equals(a.str("take"))) throw new IllegalArgumentException("Take unavailable");
                    return Result.text(latest.result().toString());
                }
                var subject = new SubjectTrack(a.obj("subject"));
                return Result.text(subject.move(a.str("style"), a.num("seconds", 4), a.num("radius", 5),
                        a.num("bearing", 0), a.bool("fit", true)).toString());
            });
        }
        if (a.has("atmosphere") && (!a.json().get("atmosphere").isJsonArray()
                || (!action.equals("frame") && !action.equals("export"))))
            throw new IllegalArgumentException("Use an atmosphere array with frame or export.");
        if (a.has("effects") && (!a.json().get("effects").isJsonArray()
                || (!action.equals("frame") && !action.equals("export"))))
            throw new IllegalArgumentException("Use an effects array with frame or export.");
        var effects = a.has("effects") ? new Effects(a.arr("effects")) : null;
        var sky = a.has("atmosphere") ? new Atmosphere(a.arr("atmosphere")) : null;
        double radius = a.num("aperture",0);
        if (!Double.isFinite(radius) || radius < 0 || radius > .25) throw new IllegalArgumentException("Invalid lens radius");
        if (Capture.busy()) throw new IllegalStateException("Wait for the current capture to finish.");
        var level = Game.call(() -> {
            Policy.requireCameras();
            if (Game.mc().level == null) throw new IllegalStateException("Join a world first");
            if (DirectorCamera.active) throw new IllegalStateException("Return to your own view before starting Director Mode.");
            return Game.mc().level;
        });
        int fps = a.i("fps",24);
        if (a.has("shutter") && (!a.json().get("shutter").isJsonPrimitive() || !a.json().get("shutter").getAsJsonPrimitive().isNumber()))
            throw new IllegalArgumentException("Use a numeric shutter angle.");
        int lensSamples = a.i("lensSamples", 8);
        if (a.num("lensSamples", 8) != lensSamples) throw new IllegalArgumentException("Choose 8 or 32 lens samples.");
        var exposure = new Exposure(radius, a.num("shutter",0), fps, lensSamples);
        if (exposure.shutter() > 0 && !a.has("replay"))
            throw new IllegalArgumentException("Enable scene replay to use motion blur.");
        boolean film = a.has("shots");
        if (film && (a.has("keys") || a.has("subject") || a.bool("record", false))) {
            throw new IllegalArgumentException("Put keys and optional tracking inside each shot. Record individual moves before editing.");
        }
        double aspect = switch (a.str("aspect","native")) {
            case "native" -> 0;
            case "16:9" -> 16.0/9;
            case "2.39:1" -> 2.39;
            case "1:1" -> 1;
            case "4:3" -> 4.0/3;
            case "9:16" -> 9.0/16;
            default -> throw new IllegalArgumentException("Unknown aspect ratio");
        };
        DirectorSequence sequence = Game.call(() -> {
            if (Game.mc().level != level) throw new IllegalStateException("World changed");
            if (film) {
                if (a.has("grade")) throw new IllegalArgumentException("Put grade inside each film shot");
                if (a.num("fps",24) != fps) throw new IllegalArgumentException("Use a whole frame rate");
                return new DirectorSequence(a.arr("shots"), fps, aspect);
            }
            return new DirectorSequence(a.arr("keys"), a.has("subject") ? new SubjectTrack(a.obj("subject"), aspect) : null, ColorGrade.read(a.json()));
        });
        if (action.equals("play")) {
            if (sequence.duration() == 0) throw new IllegalArgumentException("Add a second key for playback");
            return Game.call(() -> {
                if (Game.mc().level != level || DirectorCamera.active || Capture.busy()) {
                    throw new IllegalStateException("Camera or world changed before playback");
                }
                boolean record = a.bool("record", false);
                DirectorCamera.play(sequence);
                DirectorCamera.preview = true;
                if (!record) return Result.text("Playing in Minecraft");
                latest = new DirectorTake(sequence.duration());
                sequence.record(latest);
                return Result.text(latest.id);
            });
        }
        boolean exporting = action.equals("export");
        double initial = exporting ? 0.0 : a.num("time",0);
        if (!Double.isFinite(initial)) throw new IllegalArgumentException("Invalid playhead");
        if (!exporting && !action.equals("frame")) throw new IllegalArgumentException("Unknown director action");
        int frames = (int)Math.round(sequence.duration()*fps);
        if (exporting && (fps < 1 || fps > 60 || frames < 2 || frames > 7200)) {
            throw new IllegalArgumentException("Choose 1–60 fps and a duration of 2–7200 frames.");
        }
        boolean replay = a.has("replay");
        if (replay && (fps < 1 || fps > 60 || a.num("fps",24) != fps))
            throw new IllegalArgumentException("Use a whole frame rate from 1 to 60");
        if (replay && a.has("inFrame") && a.i("inFrame", 0) != a.num("inFrame"))
            throw new IllegalArgumentException("Use a whole replay frame");
        Capture.lock();
        try {
            boolean hud = Game.call(() -> {
                if (Game.mc().level != level || DirectorCamera.active) {
                    throw new IllegalStateException("Camera or world changed before capture");
                }
                return Game.mc().options.hideGui;
            });
            Stealth.begin();
            try {
                Game.run(() -> {
                    if (DirectorCamera.active || Game.mc().level != level) throw new IllegalStateException("Camera or world changed");
                    if (sequence.filmsSelf() && Capture.hidingPlayer()) {
                        throw new IllegalArgumentException("To film your character, set hide_player to false");
                    }
                    if (sky != null || effects != null) StudioSky.begin(level,sequence,sky,effects);
                    if (replay) {
                        boolean reverse = a.bool("reverse", false);
                        Integer start = a.has("inFrame") ? a.i("inFrame", 0) : null;
                        SceneReplay.begin(sequence, a.str("replay"), start, reverse,
                                exporting ? (frames-1.0)/fps : a.num("time", 0), !exporting,
                                a.has("timeMap") ? a.arr("timeMap") : null, fps, exposure.shutter() > 0);
                    }
                    DirectorCamera.play(sequence);
                    // The clock can wait several renders for a freeze. Never evaluate
                    // an unrelated opening shot while a later still is being prepared.
                    StudioSky.seek(sequence,initial);
                    SceneReplay.seek(sequence,initial);
                    DirectorCamera.manualTime = initial;
                    Game.mc().options.hideGui = true;
                });
                if (!exporting) {
                    try (var hold = replay ? new ExportClock(level, sequence, fps, 0) : null) {
                        if (hold != null) hold.start();
                        try (NativeImage image = image(sequence, a.num("time",0), exposure, aspect, level)) {
                            return monitor(image);
                        }
                    }
                }
                Path video = Capture.dir("videos").resolve(Capture.safeName(a.str("name","Director")) + "_"
                        + Capture.stamp() + "_" + UUID.randomUUID().toString().substring(0,8) + ".mp4");
                try (var clock = new ExportClock(level, sequence, fps, replay ? 0 : a.num("speed", 1))) {
                    clock.start();
                    try (NativeImage first = image(sequence, 0, exposure, aspect, level);
                         VideoStream stream = new VideoStream(video, first.getWidth(), first.getHeight(), fps)) {
                        stream.write(first);
                        for (int i=1; i<frames; i++) {
                            clock.seek(i);
                            try (NativeImage frame = image(sequence, (double)i/fps, exposure, aspect, level)) {
                                stream.write(frame);
                            }
                        }
                    }
                    clock.finish(frames);
                } catch (RuntimeException e) {
                    try { Files.deleteIfExists(video); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
                    throw e;
                }
                return Result.text("videos/" + video.getFileName());
            } finally {
                try {
                    Game.run(() -> {
                        StudioSky.end(sequence);
                        SceneReplay.end(sequence);
                        if (DirectorCamera.program == sequence) DirectorCamera.release();
                        Game.mc().options.hideGui = hud;
                    });
                } finally {
                    Stealth.end();
                }
            }
        } finally {
            Capture.unlock();
        }
    }

    private static NativeImage image(DirectorSequence sequence, double time, Exposure exposure, double aspect,
                                     net.minecraft.client.multiplayer.ClientLevel level) {
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Invalid playhead");
        var edit = sequence.transition(time);
        if (edit == null || edit.type().equals("glide")) return view(sequence, time, time, exposure, aspect, level);
        // Both camera samples use the same world tick and partial. Only the outer export loop seeks.
        boolean dissolve = edit.type().equals("dissolve");
        double pose = !dissolve && edit.progress() < .5 ? edit.previousTime() : time;
        NativeImage out = view(sequence, pose, time, exposure, aspect, level);
        try (NativeImage from = dissolve ? view(sequence, edit.previousTime(), time, exposure, aspect, level) : null) {
            if (from != null && (from.getWidth() != out.getWidth() || from.getHeight() != out.getHeight()))
                throw new IllegalStateException("Window changed during transition");
            double mix = dissolve ? 1 - edit.progress() : 1 - Math.abs(2 * edit.progress() - 1);
            int weight = (int)Math.round(mix * 256);
            int solid = edit.type().equals("white") ? 255 : 0;
            var dst = rgba(out);
            var src = from == null ? null : rgba(from);
            for (int i = 0; i < dst.limit(); i += 4) {
                for (int j = i; j < i + 3; j++) {
                    int a = dst.get(j) & 255, b = src == null ? solid : src.get(j) & 255;
                    dst.put(j, (byte)((a * (256 - weight) + b * weight + 128) >> 8));
                }
            }
            return out;
        } catch (RuntimeException | Error e) {
            out.close();
            throw e;
        }
    }

    // Grade after lens integration and cropping, before blending the two sides of a transition.
    private static NativeImage view(DirectorSequence sequence, double time, double sceneTime, Exposure exposure, double aspect,
                                    net.minecraft.client.multiplayer.ClientLevel level) {
        NativeImage image = captureView(sequence, time, sceneTime, exposure, aspect, level);
        try {
            var grade = sequence.grade(time);
            if (!grade.equals(ColorGrade.CLEAR)) grade.apply(rgba(image), image.getWidth(), image.getHeight());
            return image;
        } catch (RuntimeException | Error e) {
            image.close();
            throw e;
        }
    }

    /** Sample the aperture around the optical axis, converging on the focus point. */
    private static NativeImage captureView(DirectorSequence sequence, double time, double sceneTime, Exposure exposure, double aspect,
                                    net.minecraft.client.multiplayer.ClientLevel level) {
        int count = exposure.samples();
        int width = 0, height = 0, originalWidth = 0, originalHeight = 0;
        int[] sums = null;
        for (int sample=0; sample<count; sample++) {
            int ray = exposure.ray(sample);
            double turn = ray * 2.39996323;
            double r = exposure.radius() * Math.sqrt((ray+.5)/count);
            // Both sides of a dissolve share the same pose times. Hold the outgoing camera.
            double moment = sequence.exposureTime(sceneTime, exposure.offset(sample));
            double cameraTime = time == sceneTime ? moment : time;
            Game.run(() -> {
                if (Game.mc().level != level || DirectorCamera.program != sequence) {
                    throw new IllegalStateException("Camera, world or subject changed");
                }
                StudioSky.seek(sequence, moment);
                SceneReplay.seek(sequence, moment);
                sequence.sampleLens(r * Math.cos(turn), r * Math.sin(turn));
                DirectorCamera.manualTime = cameraTime;
            });
            try (NativeImage source = Capture.grabImage(sample == 0 ? 3 : 2)) {
                if (DirectorCamera.program != sequence) throw new IllegalStateException("Camera interrupted or subject lost. Check range and obstacles. For a two-shot, move back to fit both subjects.");
                int w = source.getWidth(), h = source.getHeight();
                if (sample == 0) {
                    width = (aspect == 0 ? w : Math.min(w, (int)Math.round(h*aspect))) & ~1;
                    height = (aspect == 0 ? h : Math.min(h, (int)Math.round(w/aspect))) & ~1;
                    if (width < 2 || height < 2) throw new IllegalStateException("Window too small");
                    // A pinhole frame needs only a centre crop, not three full-sized accumulation buffers.
                    if (count == 1) {
                        NativeImage crop = new NativeImage(width, height, false);
                        try {
                            var src = rgba(source);
                            var dst = rgba(crop);
                            for (int y = 0; y < height; y++) {
                                int offset = (y + (h - height) / 2) * w + (w - width) / 2;
                                dst.put(y * width * 4, src, offset * 4, width * 4);
                            }
                            return crop;
                        } catch (RuntimeException e) {
                            crop.close();
                            throw e;
                        }
                    }
                    originalWidth = w;
                    originalHeight = h;
                    sums = new int[Math.multiplyExact(width*height,3)];
                }
                if (w != originalWidth || h != originalHeight) throw new IllegalStateException("Window changed during capture");
                int[] pixels = source.getPixelsABGR();
                int offset = 0;
                for (int y=0; y<height; y++) {
                    int p = (y+(h-height)/2)*w + (w-width)/2;
                    for (int x=0; x<width; x++) {
                        int c = pixels[p++];
                        sums[offset++] += exposure.light(c & 255);
                        sums[offset++] += exposure.light((c >>> 8) & 255);
                        sums[offset++] += exposure.light((c >>> 16) & 255);
                    }
                }
            }
        }
        NativeImage out = new NativeImage(width,height,false);
        var bytes = rgba(out);
        for (int p=0; p<sums.length; p+=3) {
            bytes.put(exposure.resolve(sums[p])).put(exposure.resolve(sums[p+1])).put(exposure.resolve(sums[p+2])).put((byte)255);
        }
        return out;
    }

    /** Borrow the RGBA storage for the lifetime of the capture image. */
    private static ByteBuffer rgba(NativeImage image) {
        if (image.format() != NativeImage.Format.RGBA || image.getPointer() == 0L)
            throw new IllegalStateException("Director requires an open RGBA capture");
        return org.lwjgl.system.MemoryUtil.memByteBuffer(image.getPointer(),
                Math.multiplyExact(Math.multiplyExact(image.getWidth(), image.getHeight()), 4));
    }

    private static Result monitor(NativeImage image) {
        int w = image.getWidth(), h = image.getHeight();
        BufferedImage src = new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        src.setRGB(0,0,w,h,image.getPixels(),0,w);
        double scale = Math.min(1, 1080.0 / Math.max(w,h));
        BufferedImage view = new BufferedImage((int)(w*scale),(int)(h*scale),BufferedImage.TYPE_INT_RGB);
        var g = view.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src,0,0,view.getWidth(),view.getHeight(),null);
        g.dispose();
        try (var bytes = new ByteArrayOutputStream()) {
            ImageIO.write(view,"jpeg",bytes);
            return Result.text("Director monitor").addJpeg(Base64.getEncoder().encodeToString(bytes.toByteArray()));
        } catch (IOException e) {
            throw new IllegalStateException("Cannot make the monitor preview",e);
        }
    }
}
