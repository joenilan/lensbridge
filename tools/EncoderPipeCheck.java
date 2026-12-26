package com.dreadedzombie.lensbridge;

import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Run this with EncoderPipe on the class path. Only starts disposable Java children. */
public class EncoderPipeCheck {
    private static Process child(String action) throws Exception {
        return new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                "-cp",System.getProperty("java.class.path"),EncoderPipeCheck.class.getName(),action).start();
    }
    private static void stalled(boolean flush, boolean abort) throws Exception {
        var child=child("stall");
        long start=System.nanoTime();
        Runnable check=()->{
            if (abort && System.nanoTime()-start>TimeUnit.MILLISECONDS.toNanos(250))
                throw new IllegalStateException("cancelled");
        };
        try {
            try (var pipe=new EncoderPipe(child,check,abort?8000:500)) {
                pipe.write(new byte[flush?950_000:4_000_000]);
            }
            throw new AssertionError("Stalled encoder reported success");
        } catch (IllegalStateException e) {
            if (!e.getMessage().equals(abort?"cancelled":"ffmpeg stopped responding")) throw e;
            if (!child.waitFor(2,TimeUnit.SECONDS) || System.nanoTime()-start>TimeUnit.SECONDS.toNanos(4))
                throw new AssertionError("Encoder did not stop in time");
        } finally {
            if (child.isAlive()) child.toHandle().destroyForcibly();
        }
    }
    public static void main(String[] args) throws Exception {
        if (args.length>0) {
            if (args[0].equals("stall")) Thread.sleep(15_000);
            else if (System.in.transferTo(java.io.OutputStream.nullOutputStream())!=4_000_000) System.exit(2);
            return;
        }
        for (boolean flush:new boolean[]{true,false}) {
            stalled(flush,true);
            stalled(flush,false);
        }
        try (var pipe=new EncoderPipe(child("drain"),()->{},5000)) {
            byte[] pixels=new byte[400_000];
            for (int i=0;i<10;i++) pipe.write(pixels);
        }
        System.out.println("Encoder cancellation, stall timeout, buffered flush and successful drain passed");
    }
}
