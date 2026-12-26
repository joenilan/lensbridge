package com.dreadedzombie.lensbridge.cinema;

import com.google.gson.JsonObject;
import java.nio.ByteBuffer;
import java.util.Set;

/** Shot-local adjustments in display RGB. No game state, shader hooks or extra image buffers. */
public record ColorGrade(double exposure, double contrast, double warmth, double saturation,
                         double split, double fade, double vignette) {
    public static final ColorGrade CLEAR = new ColorGrade(0,0,0,0,0,0,0);
    private static final Set<String> FIELDS = Set.of("exposure","contrast","warmth","saturation","split","fade","vignette");

    public static ColorGrade read(JsonObject shot) {
        if (!shot.has("grade")) return CLEAR;
        if (!shot.get("grade").isJsonObject()) throw new IllegalArgumentException("Use a grade object");
        var g = shot.getAsJsonObject("grade");
        for (var key : g.keySet())
            if (!FIELDS.contains(key)) throw new IllegalArgumentException("Unknown grade field: " + key);
        return new ColorGrade(value(g,"exposure",-2,2), value(g,"contrast",-100,100),
                value(g,"warmth",-100,100), value(g,"saturation",-100,100),
                value(g,"split",-100,100), value(g,"fade",0,100), value(g,"vignette",0,100));
    }

    private static double value(JsonObject g, String key, double min, double max) {
        if (!g.has(key)) return 0;
        var v = g.get(key);
        if (v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber()) {
            double n = v.getAsDouble();
            if (Double.isFinite(n) && n >= min && n <= max) return n;
        }
        throw new IllegalArgumentException("Grade " + key + " must be a number from " + min + " to " + max);
    }

    /** During a camera glide, ease all seven dials along with the lens. */
    public ColorGrade towards(ColorGrade b, double t) {
        if (t <= 0 || equals(b)) return this;
        if (t >= 1) return b;
        double a = 1-t;
        return new ColorGrade(a*exposure+t*b.exposure, a*contrast+t*b.contrast, a*warmth+t*b.warmth,
                a*saturation+t*b.saturation, a*split+t*b.split, a*fade+t*b.fade, a*vignette+t*b.vignette);
    }

    // Keep in sync with tintFrame in the browser. Approximate stops at gamma 2.2,
    // shift shadows toward teal and highlights toward gold, then desaturate and lift blacks.
    public void apply(ByteBuffer rgba, int width, int height) {
        if (equals(CLEAR)) return;
        double gain = Math.pow(2, exposure/2.2), slope = 1 + contrast*.007;
        double sat = 1 + saturation*.01, lift = fade*.4, scale = (1 - fade*.002);
        for (int y=0, i=0; y<height; y++) {
            double dy = (y+.5)/height - .5;
            for (int x=0; x<width; x++, i+=4) {
                double r = rgba.get(i)&255, g = rgba.get(i+1)&255, b = rgba.get(i+2)&255;
                double luma = .2126*r + .7152*g + .0722*b;
                double pivot = (luma*gain - 112)*slope + 112;
                double tone = Math.clamp((pivot-116)/110,-1,1)*split;
                double temp = warmth*.32 + tone*.34;
                double dx = (x+.5)/width - .5;
                double edge = 2*(dx*dx + dy*dy);
                double falloff = 1 - vignette*.008*edge*edge;
                double mid = (pivot*scale+lift)*falloff;
                double chroma = sat*scale*falloff;
                double color = gain*slope;
                rgba.put(i, channel(mid + chroma*((r-luma)*color + temp)));
                rgba.put(i+1, channel(mid + chroma*((g-luma)*color + .07*warmth + .10*Math.abs(tone)*Math.signum(split))));
                rgba.put(i+2, channel(mid + chroma*((b-luma)*color - temp)));
            }
        }
    }

    private static byte channel(double value) {
        return (byte)Math.clamp((int)(value+.5),0,255);
    }
}
