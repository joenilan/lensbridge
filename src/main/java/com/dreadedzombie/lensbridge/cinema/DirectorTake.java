package com.dreadedzombie.lensbridge.cinema;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.UUID;

/** Bounded client-thread recording of the actual evaluated camera, independent of world state. */
public final class DirectorTake {
    public final String id = UUID.randomUUID().toString();
    private final JsonArray samples = new JsonArray();
    private final double duration;
    private double next;
    private boolean finished;

    public DirectorTake(double duration) {
        this.duration = duration;
    }

    void sample(double time, DirectorSequence.Frame frame) {
        if (finished) return;
        boolean last = time >= duration;
        if (last || (time >= next && time < duration - .01 && samples.size() < 127)) {
            double t = samples.isEmpty() ? 0 : Math.min(time, duration);
            samples.add(DirectorSequence.key(frame, t, "linear"));
            next = t + Math.max(.10, duration / 126);
        }
        finished = last;
    }

    public JsonObject result() {
        if (!finished || samples.size() < 2) {
            throw new IllegalStateException("Take incomplete. Keep the subject loaded and let playback finish.");
        }
        JsonObject doc = new JsonObject();
        doc.add("keys", samples.deepCopy());
        return doc;
    }
}
