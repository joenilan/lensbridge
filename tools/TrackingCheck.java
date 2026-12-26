import com.dreadedzombie.lensbridge.cinema.Shot;
import com.dreadedzombie.lensbridge.cinema.TrackingRig;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Development runtime classpath, Java 25. Checks projection math and a swept shot past one post. */
public class TrackingCheck {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) {
        var post = Shapes.block().move(0, 0, 3);
        double last = 6;
        for (int i = -300; i <= 400; i++) {
            double x = i / 100.0;
            var aim = new Vec3(x, .5, 0);
            var desired = new Vec3(x, .5, 6);
            var safe = TrackingRig.clear(aim, desired, area -> List.of(post));
            check(Math.abs(safe.z - last) < .07);
            check(safe.x == x && safe.y == .5 && safe.z <= 6);
            if (x >= 0 && x <= 1) check(safe.z > 2 && safe.z < 2.8);
            if (x < -1.7 || x > 2.7) check(safe.equals(desired));
            check(TrackingRig.clear(aim, desired, area -> List.of()).equals(desired));
            last = safe.z;
        }
        for (double width : new double[]{9.0/16, 1, 4.0/3, 16.0/9}) {
            for (int side = -1; side <= 1; side++) {
                for (int pitch = -45; pitch <= 45; pitch += 5) {
                    var key = new Shot(Vec3.ZERO, 0, pitch, 0, 54);
                    var framed = TrackingRig.frame(key, side, width);
                    double p = Math.toRadians(pitch), pan = Math.toRadians(framed.yaw());
                    double tilt = Math.toRadians(framed.pitch());
                    double x = -Math.sin(pan) * Math.cos(p);
                    double z = Math.cos(pan) * Math.cos(p);
                    double y = -Math.sin(p) * Math.cos(tilt) + z * Math.sin(tilt);
                    double depth = z * Math.cos(tilt) + Math.sin(p) * Math.sin(tilt);
                    check(Math.abs(y) < .00001);
                    check(Math.abs(x / (depth * width * Math.tan(Math.toRadians(27))) - side / 3.0) < .00001);
                }
            }
        }
        System.out.println("701 post positions and 228 framing samples passed");
    }
}
