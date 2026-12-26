import com.dreadedzombie.lensbridge.cinema.PairRig;
import com.dreadedzombie.lensbridge.cinema.PairRig.Actor;
import com.dreadedzombie.lensbridge.cinema.PairRig.Mode;
import com.dreadedzombie.lensbridge.cinema.Shot;
import net.minecraft.world.phys.Vec3;

/** Java 25 with compiled classes and the development runtime classpath. */
class PairCheck {
    static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }
    static void projected(Shot view, Actor actor, double window, double crop) {
        double tangent = Math.tan(Math.toRadians(view.fov())/2);
        double width = tangent*Math.min(window, crop);
        double height = tangent*Math.min(1, window/crop);
        double r = Math.toRadians(view.roll());
        Vec3 forward = Vec3.directionFromRotation(view.pitch(),view.yaw());
        Vec3 side = Vec3.directionFromRotation(0,view.yaw()+90);
        Vec3 up = side.cross(forward);
        for (int a : new int[]{-1,1}) for (int b : new int[]{-1,1}) for (int h : new int[]{0,1}) {
            var point = actor.center().add(actor.width()*a/2,actor.height()*(h-.56),actor.width()*b/2).subtract(view.pos());
            double z = point.dot(forward);
            double x = point.dot(side)/z;
            double y = point.dot(up)/z;
            check(z > 0);
            check(Math.abs(x*Math.cos(r)-y*Math.sin(r)) <= .80001*width);
            check(Math.abs(x*Math.sin(r)+y*Math.cos(r)) <= .80001*height);
        }
    }
    public static void main(String[] args) {
        int frames = 0;
        for (double window : new double[]{4.0/3,16.0/9,2.4}) {
            for (double aspect : new double[]{9.0/16,1,4.0/3,16.0/9,2.39}) {
                for (int roll : new int[]{-35,0,25}) for (int yaw = 0; yaw < 360; yaw+=15) {
                    for (int pitch = -60; pitch <= 60; pitch+=20) {
                        var forward = Vec3.directionFromRotation(pitch,yaw);
                        var view = new Shot(forward.scale(-9),yaw,pitch,roll,25);
                        var a = new Actor(new Vec3(-3.7,-.6,1),1.2,1.3);
                        var b = new Actor(new Vec3(3.7,.6,-1),.85,1.8);
                        Shot pair = PairRig.fit(view,a,b,window,aspect);
                        check(pair != null && pair.fov()>=view.fov());
                        check(pair.equals(PairRig.fit(view,b,a,window,aspect)));
                        projected(pair,a,window,aspect);
                        projected(pair,b,window,aspect);
                        frames++;
                    }
                }
            }
        }
        var lens = new Shot(Vec3.ZERO,0,0,0,55);
        var front = new Actor(new Vec3(0,0,4),1,1);
        check(PairRig.fit(lens,front,front,1,0).equals(lens));
        check(PairRig.fit(lens,front,new Actor(new Vec3(0,0,-3),1,1),1,0)==null);
        check(PairRig.fit(lens,front,new Actor(new Vec3(20,0,1),1,1),1,0)==null);
        for (double at : new double[]{.2,.35,.5,.74,.8}) {
            double last = 0;
            for (int i=0;i<=1000;i++) {
                double t = i/1000.0;
                double w = Mode.A_TO_B.weight(t,at);
                check(w>=last && w<=1 && w+Mode.B_TO_A.weight(t,at)==1);
                check(Mode.BOTH.weight(t,at)==.5);
                last = w;
            }
            check(Mode.A_TO_B.weight(0,at)==0 && last==1 && Mode.A_TO_B.weight(at,at)==.5);
        }
        System.out.println(frames+" pair compositions, 5,005 handoff samples, symmetry and rejection checks passed");
    }
}
