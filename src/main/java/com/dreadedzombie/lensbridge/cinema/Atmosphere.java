package com.dreadedzombie.lensbridge.cinema;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Set;

/** Global film track. The camera clock drives the sky independently of recorded actor time. */
public final class Atmosphere {
    public record Sky(int day, float rain, float fog, float light) {}
    private record Key(double at, Sky sky, String ease) {}
    private static final Set<String> FIELDS = Set.of("at","day","rain","fog","light","ease");
    private final Key[] keys;

    public Atmosphere(JsonArray input) {
        if (input.isEmpty() || input.size() > 24) throw new IllegalArgumentException("Use 1–24 atmosphere keys.");
        keys = new Key[input.size()];
        for (int i=0; i<keys.length; i++) {
            if (!input.get(i).isJsonObject()) throw new IllegalArgumentException("Use an atmosphere key object.");
            JsonObject k = input.get(i).getAsJsonObject();
            if (!FIELDS.containsAll(k.keySet())) throw new IllegalArgumentException("Unknown atmosphere field.");
            double at = number(k,"at",-1,0,1), day = number(k,"day",-1,0,23999);
            if (i == 0 ? at != 0 : at <= keys[i-1].at)
                throw new IllegalArgumentException("Atmosphere positions start at 0 and increase up to 1.");
            if (day != Math.floor(day)) throw new IllegalArgumentException("Use whole daylight ticks.");
            String ease = !k.has("ease") ? "smooth" : k.get("ease").isJsonPrimitive() ? k.get("ease").getAsString() : "";
            if (!ease.equals("smooth") && !ease.equals("linear") && !ease.equals("hold"))
                throw new IllegalArgumentException("Use smooth, linear or hold for sky easing.");
            keys[i] = new Key(at, new Sky((int)day, (float)number(k,"rain",0,0,1),
                    (float)number(k,"fog",0,0,1), (float)number(k,"light",1,.2,1.5)), ease);
        }
    }

    private static double number(JsonObject k, String name, double fallback, double min, double max) {
        var v = k.get(name);
        double n = v == null ? fallback : v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() ? v.getAsDouble() : Double.NaN;
        if (!(n >= min && n <= max))
            throw new IllegalArgumentException("Atmosphere " + name + " must be between " + min + " and " + max);
        return n;
    }

    public Sky at(double fraction) {
        if (!Double.isFinite(fraction)) throw new IllegalArgumentException("Invalid sky position.");
        Key a = keys[0];
        if (fraction <= 0) return a.sky;
        for (int i=1; i<keys.length; i++) {
            Key b = keys[i];
            if (fraction < b.at) {
                if (a.ease.equals("hold")) return a.sky;
                double u = (fraction-a.at)/(b.at-a.at);
                if (a.ease.equals("smooth")) u = u*u*(3-2*u);
                // Cross midnight by the short route. A half-day tie goes forward.
                int delta = b.sky.day-a.sky.day;
                if (delta > 12000) delta -= 24000;
                if (delta <= -12000) delta += 24000;
                return new Sky(Math.floorMod((int)Math.round(a.sky.day + delta*u),24000),
                        mix(a.sky.rain,b.sky.rain,u), mix(a.sky.fog,b.sky.fog,u), mix(a.sky.light,b.sky.light,u));
            }
            a = b;
        }
        return a.sky;
    }

    private static float mix(float a,float b,double u) { return (float)(a+(b-a)*u); }
}
