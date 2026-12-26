import com.dreadedzombie.lensbridge.cinema.*;
import com.google.gson.JsonParser;
import net.minecraft.world.phys.Vec3;

/** Standalone with Java 25 and the development runtime classpath. */
class OpticsCheck {
    static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    public static void main(String[] args) {
        var shot=new Shot(Vec3.ZERO,0,0,0,45);
        var a=new Vec3(-1,1,2);
        var b=new Vec3(1,-2,8);
        for (int i=0;i<=1000;i++) {
            double u=i/1000.;
            double focus=Exposure.focus(shot,a,b,PairRig.Mode.A_TO_B.weight(u,.5));
            double reverse=Exposure.focus(shot,a,b,PairRig.Mode.B_TO_A.weight(1-u,.5));
            check(Math.abs(focus-reverse)<1e-5);
            if (i<=320) check(Math.abs(focus-2)<1e-5);
            if (i==500) check(Math.abs(focus-3.2)<1e-5);
            if (i>=680) check(Math.abs(focus-8)<1e-5);
        }
        var list=JsonParser.parseString("""
            [{"frames":10,"keys":[{"x":1,"y":2,"z":3,"ease":"cut"},{"x":2,"y":2,"z":3,"time":0.35},
                                   {"x":3,"y":2,"z":3,"time":1}]},
             {"frames":5,"keys":[{"x":4,"y":2,"z":3}]}]
            """).getAsJsonArray();
        int samples=0;
        for (int fps=1;fps<=60;fps++) {
            var film=new DirectorSequence(list,fps);
            for (int quality : new int[]{8,32}) for (double radius : new double[]{0,.12}) for (int angle : new int[]{0,90,180,270,360}) {
                var exposure=new Exposure(radius,angle,fps,quality);
                check(exposure.samples()==(radius>0?quality:angle==0?1:4));
                for (int c=0;c<=255;c++)
                    check((exposure.resolve(exposure.light(c)*exposure.samples())&255)==c);
                int rays=0;
                for (int i=0;i<exposure.samples();i++) {
                    int ray=exposure.ray(i);
                    check(ray>=0&&ray<exposure.samples()&&(rays & (1<<ray))==0);
                    rays |= 1<<ray;
                    double offset=exposure.offset(i);
                    check(angle==0 ? offset==0 : offset>0&&offset<angle/360./fps);
                    check(film.at(film.exposureTime(3./fps,offset)).shot().pos().x==1);
                    check(film.exposureTime(9.99/fps,offset)<10./fps);
                    check(film.exposureTime(10./fps,offset)>=10./fps);
                    samples++;
                }
            }
        }
        var exposure=new Exposure(0,360,20);
        check((exposure.resolve(exposure.light(255)*2)&255)==188);
        var map=new ReplayTimeMap(JsonParser.parseString("""
            [{"at":0,"source":0},{"at":10,"source":30},{"at":20,"source":30},{"at":30,"source":0}]
            """).getAsJsonArray(),31,20);
        for (int i=0;i<4;i++) {
            double offset=exposure.offset(i);
            check(map.source(.5+offset,true)==30);
            check(map.source(offset,true)+map.source(1+offset,true)==30);
        }
        check(map.source(.025,true)==2 && map.applyAsInt(.025)==3);
        for(double bad : new double[]{-1,361,Double.NaN,Double.POSITIVE_INFINITY}){
            try {new Exposure(0,bad,24);throw new AssertionError();} catch(IllegalArgumentException ok){}
        }
        System.out.println("Optics passed 1,001 rack positions, "+samples+" shutter rays, linear light, cut isolation, holds and reverse");
    }
}
