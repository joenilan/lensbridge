import com.dreadedzombie.lensbridge.cinema.Effects;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;

/** Check seek order, timing and limits without launching a client. */
public class EffectsCheck {
    record Sample(Effects.Kind kind,double x,double y,double z,double size,double alpha,int rgb) {}
    static Effects read(String json) {
        return new Effects(JsonParser.parseString(json).getAsJsonArray());
    }
    static List<Sample> frame(Effects effects,double time) {
        var list=new ArrayList<Sample>();
        effects.sample(time,4,(kind,x,y,z,size,alpha,rgb)->{
            check(Double.isFinite(x+y+z) && size>0 && alpha>0 && alpha<=1);
            list.add(new Sample(kind,x,y,z,size,alpha,rgb));
        });
        return list;
    }
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static void invalid(String json) {
        try { read(json); throw new AssertionError(json); }
        catch (IllegalArgumentException expected) { }
    }
    public static void main(String[] args) {
        String base="{x:0,y:8,z:-3,kind:";
        int samples=0;
        for (var kind:Effects.Kind.values()) {
            String source=base+kind.name().toLowerCase(java.util.Locale.ROOT);
            var moving=read("["+source+"}]");
            var stopped=read("["+source+",rate:0}]");
            var timed=read("["+source+",from:0.25,to:0.75}]");
            check(frame(timed,.99).isEmpty() && frame(timed,1).isEmpty() && frame(timed,3).isEmpty());
            check(frame(timed,2).equals(frame(moving,2)));
            check(!frame(moving,1).equals(frame(moving,2)));
            check(frame(stopped,0).equals(frame(stopped,3)));
            check(frame(moving,2).equals(frame(read("["+source+",rate:2}]"),1)));
            check(!frame(moving,1).equals(frame(read("["+source+",seed:2}]"),1)));
            for (int fps=1;fps<=60;fps++) {
                for (int i=0;i<fps;i++) {
                    double t=(double)i/fps;
                    var a=frame(moving,t);
                    frame(moving,3-t);
                    check(a.equals(frame(moving,t)) && !a.isEmpty());
                    samples++;
                }
            }
        }
        String key=base+"pollen";
        for (String bad:new String[]{"[]","[{}]","[null]","[{x:0,y:8,z:1,kind:bad}]",
                "["+(key+"},").repeat(8)+key+"}]","[{kind:mist,y:4,z:6}]"}) invalid(bad);
        for (String bad:new String[]{"from:0.5,to:0.4","strength:2","seed:1.5","rate:-1","radius:0",
                "height:17","to:2","rate:true","seed:'5'","noise:0"}) invalid("["+key+","+bad+"}]");
        System.out.println("Effects passed "+samples+" random-access checks across five kinds, timing, rate and validation");
    }
}
