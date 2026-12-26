import com.dreadedzombie.lensbridge.cinema.DirectorSequence;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/** Run with Java 25 and the development runtime classpath. No client or world required. */
public class TransitionCheck {
    private static JsonObject still(int frames, int x, int yaw) {
        var key = new JsonObject();
        key.addProperty("x", x);
        key.addProperty("y", 10);
        key.addProperty("z", 1);
        key.addProperty("yaw", yaw);
        var keys = new JsonArray();
        keys.add(key);
        var shot = new JsonObject();
        shot.addProperty("frames", frames);
        shot.add("keys", keys);
        return shot;
    }

    private static DirectorSequence edit(int fps, String type, double length) {
        var shots = new JsonArray();
        shots.add(still(23, 0, 170));
        var next = still(28, 20, -170);
        var transition = new JsonObject();
        transition.addProperty("type", type);
        transition.addProperty("frames", length);
        next.add("transition", transition);
        shots.add(next);
        return new DirectorSequence(shots, fps);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        for (int fps = 1; fps <= 60; fps++) {
            for (var type : new String[]{"dissolve", "black", "white", "glide"}) {
                for (int n = 2; n <= 28; n++) {
                    var seq = edit(fps, type, n);
                    check(seq.duration() == 51.0 / fps);
                    check(seq.transition(22.0 / fps) == null);
                    double last = 0;
                    for (int i = 1; i < n; i++) {
                        double time = (22.0 + i) / fps;
                        var blend = seq.transition(time);
                        check(blend != null && blend.type().equals(type));
                        check(blend.progress() > last && blend.progress() < 1);
                        check(seq.at(blend.previousTime()).shot().pos().x == 0);
                        last = blend.progress();
                        if (i == n / 2 && (n % 2 == 0 || type.equals("white") || type.equals("black"))) {
                            check(Math.abs(last - .5) < 1e-8);
                            if (type.equals("glide")) {
                                var pose = seq.eval(time, 0, null);
                                check(Math.abs(pose.pos().x - 10) < .0001 && Math.abs(pose.yaw() - 180) < .001);
                            }
                        }
                    }
                    check(seq.transition((22.0 + n) / fps) == null);
                    check(seq.at((22.0 + n) / fps).shot().pos().x == 20);
                }
            }
        }
        for (double invalid : new double[]{0, 1, 2.7, 29, Double.NaN}) {
            try {
                edit(24, "dissolve", invalid);
                throw new AssertionError();
            } catch (IllegalArgumentException expected) {}
        }
        System.out.println("Transition checks passed at 1–60 fps for 2–28 frame edits");
    }
}
