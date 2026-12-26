import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Regenerate the five original particle atlas masks. Run from this checkout with Java 25. */
public class EffectSprites {
    public static void main(String[] args) throws Exception {
        var target=Path.of("src/main/resources/assets/lensbridge/textures/particle");
        java.nio.file.Files.createDirectories(target);
        for (String name:new String[]{"fireflies","pollen","embers","shafts","mist"}) {
            int n=switch (name) { case "shafts","mist" -> 128; case "fireflies" -> 64; default -> 16; };
            var image=new BufferedImage(n,n,BufferedImage.TYPE_INT_ARGB);
            for (int i=0;i<n;i++) for (int j=0;j<n;j++) {
                double x=(2.*i+1)/n-1,y=(2.*j+1)/n-1,d=x*x+y*y;
                double a=switch (name) {
                    case "fireflies" -> Math.exp(-150*d)+.55*Math.exp(-5*d);
                    case "pollen" -> Math.exp(-3*d);
                    case "embers" -> Math.exp(-10*x*x-2.9*y*y);
                    case "shafts" -> Math.exp(-62*x*x-2.8*y*y)*(.79+.16*Math.cos(83*x)+.05*Math.cos(184*x));
                    default -> Math.exp(-3*x*x-22*y*y)*(.8+.13*Math.cos(12*x+9*y)+.07*Math.cos(22*x-15*y));
                };
                image.setRGB(i,j,((int)Math.round(255*Math.min(1,a))<<24)|0xffffff);
            }
            ImageIO.write(image,"png",target.resolve("studio_"+name+".png").toFile());
        }
    }
}
