package com.dreadedzombie.lensbridge.cinema;

import net.minecraft.world.phys.Vec3;

/** A shutter opens at the output timestamp. Share lens and time samples to bound render cost. */
public record Exposure(double radius, double shutter, int fps, int lensSamples) {
    public Exposure(double radius, double shutter, int fps) {
        this(radius, shutter, fps, 8);
    }

    public Exposure {
        if (lensSamples != 8 && lensSamples != 32)
            throw new IllegalArgumentException("Use 8 or 32 lens samples.");
        if (!(shutter >= 0 && shutter <= 360) || shutter > 0 && (fps < 1 || fps > 60))
            throw new IllegalArgumentException("Choose a replay shutter angle from 0 to 360 degrees and 1–60 fps.");
    }

    public int samples() { return radius > 0 ? lensSamples : shutter > 0 ? 4 : 1; }
    public double offset(int i) { return shutter == 0 ? 0 : (i+.5)/samples()*shutter/360/fps; }

    // Interleave inner and outer rays so lens radius does not grow with shutter time.
    public int ray(int i) { return shutter == 0 || radius == 0 ? i : Integer.reverse(i) >>> (32-Integer.numberOfTrailingZeros(lensSamples)); }

    /** Interpolate optical power. A linear change in reciprocal depth changes defocus evenly. */
    public static double focus(Shot shot, Vec3 a, Vec3 b, double weight) {
        Vec3 forward = Vec3.directionFromRotation(shot.pitch(), shot.yaw());
        double near = Math.clamp(a.subtract(shot.pos()).dot(forward), .2, 512);
        double far = Math.clamp(b.subtract(shot.pos()).dot(forward), .2, 512);
        return 1 / ((1-weight)/near + weight/far);
    }

    // Accumulate shutter samples in linear light. Preserve the old still lens path at zero shutter.
    private static final int[] LINEAR = new int[256];
    private static final byte[] DISPLAY = new byte[65536];
    static {
        for (int i=0; i<LINEAR.length; i++) {
            double v = i/255.;
            LINEAR[i] = (int)Math.round(65535*(v <= .04045 ? v/12.92 : Math.pow((v+.055)/1.055,2.4)));
        }
        for (int i=0; i<DISPLAY.length; i++) {
            double v = i/65535.;
            DISPLAY[i] = (byte)Math.round(255*(v <= .0031308 ? 12.92*v : 1.055*Math.pow(v,1/2.4)-.055));
        }
    }
    public int light(int value) { return shutter == 0 ? value : LINEAR[value]; }
    public byte resolve(int sum) {
        return shutter == 0 ? (byte)(sum/samples()) : DISPLAY[(sum+samples()/2)/samples()];
    }
}
