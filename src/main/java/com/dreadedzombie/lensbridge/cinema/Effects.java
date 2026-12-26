package com.dreadedzombie.lensbridge.cinema;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Set;
import java.util.SplittableRandom;

/** Stateless, world-space emitters. Every sample is a pure function of the output clock. */
public final class Effects {
    public enum Kind {
        POLLEN(112), FIREFLIES(44), EMBERS(80), MIST(12), SHAFTS(3);
        final int count;
        Kind(int count) { this.count=count; }
    }

    @FunctionalInterface
    public interface Sink {
        void emit(Kind kind, double x, double y, double z, double size, double alpha, int rgb);
    }

    private record Source(Kind kind, double x, double y, double z, double radius, double height,
                          double from, double to, double strength, double rate, int seed) {}
    private static final Set<String> FIELDS = Set.of("kind","x","y","z","radius","height","from","to","strength","rate","seed");
    private final Source[] sources;

    public Effects(JsonArray list) {
        if (list.isEmpty() || list.size()>8) throw new IllegalArgumentException("Use 1–8 effects.");
        sources=new Source[list.size()];
        for (int i=0;i<sources.length;i++) {
            if (!list.get(i).isJsonObject()) throw new IllegalArgumentException("Use effect objects.");
            var k=list.get(i).getAsJsonObject();
            if (!FIELDS.containsAll(k.keySet())) throw new IllegalArgumentException("Unknown effect field.");
            Kind kind;
            try {
                var v=k.get("kind");
                if (v==null || !v.isJsonPrimitive()) throw new IllegalArgumentException();
                kind=Kind.valueOf(v.getAsString().toUpperCase(Locale.ROOT));
                if (!kind.name().toLowerCase(Locale.ROOT).equals(v.getAsString())) throw new IllegalArgumentException();
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Choose pollen, fireflies, embers, mist or shafts.");
            }
            double from=num(k,"from",0,0,1),to=num(k,"to",1,0,1),seed=num(k,"seed",1,0,65535);
            if (from>=to || seed!=Math.floor(seed)) throw new IllegalArgumentException("Use from < to and an integer seed.");
            sources[i]=new Source(kind,num(k,"x",Double.NaN,-3e7,3e7),num(k,"y",Double.NaN,-2048,2048),
                    num(k,"z",Double.NaN,-3e7,3e7),num(k,"radius",3,.1,16),num(k,"height",3,.1,16),
                    from,to,num(k,"strength",1,0,1),num(k,"rate",1,0,4),(int)seed);
        }
    }

    private static double num(JsonObject k,String field,double fallback,double min,double max) {
        var v=k.get(field);
        double n=v==null ? fallback : v.isJsonPrimitive() && v.getAsJsonPrimitive().isNumber() ? v.getAsDouble() : Double.NaN;
        if (!(n>=min && n<=max)) throw new IllegalArgumentException("Effect "+field+" must be between "+min+" and "+max);
        return n;
    }

    public void sample(double seconds,double duration,Sink sink) {
        if (!Double.isFinite(seconds) || !Double.isFinite(duration) || duration<0)
            throw new IllegalArgumentException("Invalid effects clock.");
        double at=duration==0?0:Math.clamp(seconds/duration,0,1);
        for (var s:sources) {
            if (at<s.from || at>s.to) continue;
            double fade=Math.min(.08,(s.to-s.from)/2);
            double gain=s.strength*(s.from==0?1:smooth((at-s.from)/fade))*(s.to==1?1:smooth((s.to-at)/fade));
            if (gain>0) draw(s,Math.max(0,seconds)*s.rate,gain,sink);
        }
    }

    private static double smooth(double t) {
        t=Math.clamp(t,0,1);
        return t*t*(3-2*t);
    }

    private static void draw(Source s,double t,double gain,Sink out) {
        var r=new SplittableRandom(s.seed);
        for (int i=0;i<s.kind.count;i++) {
            double angle=r.nextDouble()*Math.TAU, distance=Math.sqrt(r.nextDouble())*s.radius;
            double phase=r.nextDouble()*Math.TAU, speed=.65+r.nextDouble()*.7;
            double a=phase+t*speed, u=r.nextDouble(), scale=.7+r.nextDouble()*.6;
            double x=s.x+Math.cos(angle)*distance,z=s.z+Math.sin(angle)*distance;
            double drift=Math.min(s.radius*.23,.65);
            switch (s.kind) {
                case POLLEN -> {
                    double f=(u+t*speed*.095)%1;
                    out.emit(s.kind,x+drift*Math.sin(a*.8),s.y+s.height*(1-f),z+drift*Math.cos(a*.54),
                            .034*scale,gain*smooth(7*Math.min(f,1-f))*.87,0xffe49a);
                }
                case FIREFLIES -> {
                    double pulse=.22+.78*Math.pow(.5+.5*Math.sin(a*2.2),2);
                    out.emit(s.kind,x+drift*Math.sin(a*1.4),s.y+s.height*(.12+.76*u+.1*Math.sin(a*1.8)),
                            z+drift*Math.cos(a),(.09+.1*pulse)*scale,gain*pulse,0xfffa78);
                }
                case EMBERS -> {
                    double f=(u+t*speed*.31)%1;
                    out.emit(s.kind,x+drift*f*Math.sin(a*3),s.y+s.height*(1-(1-f)*(1-f)),z+drift*f*Math.cos(a*2),
                            .062*scale*(1-.65*f),gain*smooth(10*f)*smooth(2*(1-f)),f<.33?0xffdb6a:0xff7335);
                }
                case MIST -> out.emit(s.kind,x+drift*Math.sin(.52*a),s.y+s.height*(.5+.28*Math.sin(.35*a)),
                        z+drift*Math.cos(.48*a),Math.min(s.radius*.8,s.height*2.8)*scale,
                        gain*(.24+.07*Math.sin(a*.58)),0xd3deec);
                case SHAFTS -> out.emit(s.kind,x,s.y+s.height*.5,z,s.height*.55,
                        gain*(.32+.08*Math.sin(a*.72)),0xffe2a3);
            }
        }
    }
}
