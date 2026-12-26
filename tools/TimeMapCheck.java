import com.dreadedzombie.lensbridge.cinema.ReplayTimeMap;
import com.google.gson.JsonParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Run with compiled main classes and Gson on the classpath. */
class TimeMapCheck {
    static ReplayTimeMap map(String json) {
        return new ReplayTimeMap(JsonParser.parseString(json).getAsJsonArray(), 96, 24);
    }
    static void invalid(String json) {
        try { map(json); } catch (IllegalArgumentException ok) { return; }
        throw new AssertionError(json);
    }
    static void check(int n, int expected) {
        if (n != expected) throw new AssertionError(n + " != " + expected);
    }
    public static void main(String[] args) {
        var pairs = new JsonArray();
        for (int[] pair : new int[][]{{0,0},{50,51},{117,51},{167,95},{262,0}}) {
            var p = new JsonObject();
            p.addProperty("at",pair[0]);
            p.addProperty("source",pair[1]);
            pairs.add(p);
        }
        int count = 0;
        for (int fps = 1; fps <= 60; fps++) {
            var curve = new ReplayTimeMap(pairs, 96, fps);
            for (int frame = 299; frame >= 0; frame--) {
                int expected = frame <= 50 ? (int)Math.round(frame*51.0/50) : frame <= 117 ? 51
                        : frame <= 167 ? 51+(int)Math.round((frame-117)*44.0/50) : Math.max(0,262-frame);
                check(curve.applyAsInt((double)frame/fps), expected);
                count++;
            }
        }
        for (var ease : new String[]{"in","out","smooth","linear"}) {
            var curve = map("[{\"at\":0,\"source\":0,\"ease\":\"" + ease + "\"},{\"at\":24,\"source\":64}]");
            check(curve.applyAsInt(.25), switch (ease) {
                case "in" -> 4;
                case "out" -> 28;
                case "smooth" -> 10;
                default -> 16;
            });
            check(curve.applyAsInt(1),64);
        }
        check(map("[{\"at\":0,\"source\":21}]").applyAsInt(300),21);
        invalid("[]");
        invalid("[null]");
        invalid("[{\"at\":1,\"source\":0}]");
        invalid("[{\"at\":0,\"source\":-1}]");
        invalid("[{\"at\":0,\"source\":96}]");
        invalid("[{\"at\":0,\"source\":1.5}]");
        invalid("[{\"at\":0,\"source\":\"2\"}]");
        invalid("[{\"at\":0,\"source\":1,\"ease\":\"cut\"}]");
        invalid("[{\"at\":0,\"source\":0},{\"at\":0,\"source\":1}]");
        invalid("[{\"at\":0,\"source\":0},{\"at\":7200,\"source\":1}]");
        System.out.println(count + " time-map samples, hold, reverse, easing, end stops and invalid input passed");
    }
}
