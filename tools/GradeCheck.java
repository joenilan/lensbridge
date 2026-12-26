import com.dreadedzombie.lensbridge.cinema.ColorGrade;
import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import com.google.gson.JsonParser;
import java.nio.ByteBuffer;
import java.util.Arrays;

/** Run with Java 25 and the development runtime classpath. No game or window needed. */
public class GradeCheck {
    static void require(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    static ColorGrade parse(String json) {
        return ColorGrade.read(JsonParser.parseString("{\"grade\":"+json+"}").getAsJsonObject());
    }
    static int channel(ByteBuffer b, int i) { return b.get(i)&255; }

    public static void main(String[] args) {
        for (String bad : new String[]{"false","[]","null","{\"a\":0}","{\"warmth\":null}",
                "{\"vignette\":-1}","{\"fade\":101}","{\"contrast\":true}","{\"split\":\"2\"}",
                "{\"exposure\":1e990}","{\"saturation\":-101}"}) {
            try { parse(bad); throw new AssertionError(bad); }
            catch (IllegalArgumentException expected) {}
        }
        var pixels = ByteBuffer.allocate(256*4);
        for (int i=0;i<256;i++) pixels.putInt(i*4, i*0x01030507);
        var original = pixels.array().clone();
        parse("{}").apply(pixels,16,16);
        require(Arrays.equals(original,pixels.array()));
        parse("{\"saturation\":-100}").apply(pixels,16,16);
        for (int i=0;i<1024;i+=4) {
            require(pixels.get(i)==pixels.get(i+1) && pixels.get(i)==pixels.get(i+2));
            require(original[i+3]==pixels.get(i+3));
        }
        var grid=ByteBuffer.allocate(36);
        Arrays.fill(grid.array(),(byte)128);
        parse("{\"warmth\":100,\"vignette\":100}").apply(grid,3,3);
        require(channel(grid,16)==160 && channel(grid,17)==135 && channel(grid,18)==96);
        require(grid.get(0)==grid.get(32) && channel(grid,0)<channel(grid,4) && channel(grid,4)<160);
        for (String type : new String[]{"glide","black","white","dissolve"}) {
            var shots=JsonParser.parseString("""
                [{"keys":[{"x":1,"y":1,"z":1}],"frames":17,"grade":{"warmth":80}},
                 {"keys":[{"x":1,"y":1,"z":1}],"frames":12,"grade":{"warmth":-80},
                 "transition":{"type":"%s","frames":8}}]
                """.formatted(type)).getAsJsonArray();
            for (int fps=1;fps<=60;fps++) {
                var seq=new DirectorSequence(shots,fps);
                require(seq.grade(16.0/fps).warmth()==80 && seq.grade(24.0/fps).warmth()==-80);
                var mid=20.0/fps;
                require(seq.grade(seq.transition(mid).previousTime()).warmth()==80);
                require(Math.abs(seq.grade(mid).warmth()-(type.equals("glide")?0:-80))<1e-9);
            }
        }
        System.out.println("Grade validation, identity, alpha, monochrome, warmth, vignette and 240 transitions passed");
    }
}
