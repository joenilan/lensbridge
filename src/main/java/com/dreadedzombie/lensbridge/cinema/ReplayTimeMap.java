package com.dreadedzombie.lensbridge.cinema;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.function.DoubleToIntFunction;

/** Sparse absolute frame pairs. Output time always runs forward, even when the cast runs backwards. */
public final class ReplayTimeMap implements DoubleToIntFunction {
    private record Point(int at, int source, String ease) {
        double weight(double t) {
            return switch (ease) {
                case "in" -> t*t;
                case "out" -> t*(2-t);
                case "smooth" -> t*t*(3-2*t);
                default -> t;
            };
        }
    }

    private final Point[] points;
    private final int fps;

    public ReplayTimeMap(JsonArray pairs, int frames, int fps) {
        if (pairs.isEmpty() || pairs.size() > 64 || fps < 1 || fps > 60)
            throw new IllegalArgumentException("Use 1–64 time points at 1–60 output fps.");
        this.fps = fps;
        points = new Point[pairs.size()];
        for (int i = 0; i < pairs.size(); i++) {
            if (!pairs.get(i).isJsonObject()) throw new IllegalArgumentException("Each time point needs at and source.");
            var pair = pairs.get(i).getAsJsonObject();
            int at = frame(pair, "at", Math.min(7200, 300*fps));
            int source = frame(pair, "source", frames);
            if (i == 0 ? at != 0 : at <= points[i-1].at)
                throw new IllegalArgumentException("Output frames must start at zero and strictly increase.");
            var ease = pair.get("ease");
            String curve = ease == null ? "linear" : ease.isJsonPrimitive() ? ease.getAsString() : "";
            if (!curve.equals("linear") && !curve.equals("smooth") && !curve.equals("in") && !curve.equals("out"))
                throw new IllegalArgumentException("Choose linear, smooth, in or out for time easing.");
            points[i] = new Point(at, source, curve);
        }
    }

    private static int frame(JsonObject obj, String name, int limit) {
        var value = obj.get(name);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double n = value.getAsDouble();
            if (n >= 0 && n < limit && n == Math.floor(n)) return (int)n;
        }
        throw new IllegalArgumentException("Choose a whole " + name + " frame from 0 to " + (limit-1));
    }

    @Override public int applyAsInt(double time) {
        return source(time, false);
    }

    /** Shutter rays move continuously between output frames while poses remain discrete. */
    public int source(double time, boolean subframe) {
        if (!Double.isFinite(time) || time < 0 || time > 300) throw new IllegalArgumentException("Invalid replay time");
        double frame = subframe ? time*fps : Math.round(time*fps);
        Point left = points[0];
        for (int i = 1; i < points.length; i++) {
            Point right = points[i];
            if (frame < right.at) {
                double u = (double)(frame-left.at)/(right.at-left.at);
                return (int)Math.round(left.source + (right.source-left.source)*left.weight(u));
            }
            left = right;
        }
        return left.source;
    }
}
