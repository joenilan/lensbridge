import com.dreadedzombie.lensbridge.cinema.Atmosphere;
import com.google.gson.JsonParser;

/** Standalone track checks. Run with the built classes and Gson on the classpath. */
public class AtmosphereCheck {
    static Atmosphere track(String json) {
        return new Atmosphere(JsonParser.parseString(json).getAsJsonArray());
    }
    static void check(boolean value) {
        if (!value) throw new AssertionError();
    }
    static void invalid(String json) {
        try { track(json); throw new AssertionError(json); }
        catch (IllegalArgumentException expected) { }
    }
    public static void main(String[] args) {
        var over = track("""
                [{"at":0,"day":23000,"ease":"linear"},
                 {"at":0.5,"day":1000,"rain":1,"light":0.5,"fog":0.5,"ease":"hold"},
                 {"at":0.8,"day":4000}]
                """);
        check(over.at(-1).equals(new Atmosphere.Sky(23000,0,0,1)));
        check(over.at(.25).equals(new Atmosphere.Sky(0,.5f,.25f,.75f)));
        check(over.at(.5).equals(over.at(.7999)));
        check(over.at(.8).day()==4000 && over.at(.8).equals(over.at(1)));
        check(over.at(.25).day()==0); // random access after a cut
        var backwards = track("[{at:0,day:1000},{at:1,day:23000}]");
        check(backwards.at(.25).day()==688 && backwards.at(.75).day()==23313);
        check(track("[{at:0,day:18000},{at:1,day:6000}]").at(.5).day()==0);
        check(track("[{at:0,day:2}]").at(1).day()==2);
        try { over.at(Double.NaN); throw new AssertionError(); }
        catch (IllegalArgumentException expected) { }
        for (String bad : new String[]{"[]","[null]","[{}]","[{at:0}]","[{at:0.1,day:20}]",
                "[{at:0,day:2},{at:0,day:3}]","[{at:0,day:0},{at:1.1,day:3}]",
                "[{at:0,day:0},{at:0.8,day:2},{at:0.3,day:1}]",
                "[{at:0,day:0},"+"{at:1,day:1},".repeat(23)+"{at:1,day:1}]"}) invalid(bad);
        for (String bad : new String[]{"day:-1","day:24000","day:3.5","day:'2'","day:null",
                "day:1,rain:2","day:1,fog:-0.1","day:1,light:0","day:1,light:1.51",
                "day:1,ease:'fast'","day:1,weather:true"}) invalid("[{at:0,"+bad+"}]");
        var ramp = track("[{at:0,day:6000,ease:linear},{at:1,day:18000,rain:1}]");
        int frames = 0;
        for (int fps=1; fps<=60; fps++) {
            // Seek backwards to exercise random-access previews and replay holds.
            for (int i=4*fps-1; i>=0; i--) {
                double t = (double)i/fps/4;
                var sky = ramp.at(t);
                check(sky.day()==Math.round(6000+12000*t));
                check(Math.abs(sky.rain()-t)<1e-6);
                frames++;
            }
        }
        System.out.println("Atmosphere passed " + frames + " frames at 1–60 fps, midnight, easing and invalid tracks");
    }
}
