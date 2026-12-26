package com.dreadedzombie.lensbridge;

import java.io.BufferedOutputStream;
import java.io.OutputStream;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Keep the capture owner responsive while an external encoder has back pressure. */
final class EncoderPipe implements AutoCloseable {
    private final Process encoder;
    private final OutputStream out;
    private final Runnable check;
    private final long stallMillis;
    private boolean closed;

    EncoderPipe(Process encoder, Runnable check, long stallMillis) {
        this.encoder = encoder;
        this.out = new BufferedOutputStream(encoder.getOutputStream(), 1 << 20);
        this.check = check;
        this.stallMillis = stallMillis;
    }

    // Wait for each write before the caller reuses its pixel buffer. The owner holds the
    // capture lock, so only that thread can observe Capture.checkCancelled().
    void write(byte[] frame) {
        run(() -> { out.write(frame); return null; }, stallMillis);
    }

    private void run(Callable<Void> io, long limitMillis) {
        if (closed) throw new IllegalStateException("Encoder is closed");
        var task = new FutureTask<>(io);
        boolean completed = false;
        try {
            check.run();
            long start = System.nanoTime();
            Thread.ofVirtual().name("lensbridge-encoder-io").start(task);
            while (true) {
                try {
                    task.get(100, TimeUnit.MILLISECONDS);
                    check.run();
                    completed = true;
                    return;
                } catch (TimeoutException waiting) {
                    check.run();
                    if (System.nanoTime()-start >= TimeUnit.MILLISECONDS.toNanos(limitMillis))
                        throw new IllegalStateException("ffmpeg stopped responding");
                }
            }
        } catch (ExecutionException e) {
            throw new IllegalStateException("ffmpeg failed while encoding", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Encoder interrupted", e);
        } finally {
            if (!completed) {
                closed = true;
                // Process.destroyForcibly can itself wait on the writer's stream lock.
                encoder.toHandle().destroyForcibly();
                task.cancel(true);
            }
        }
    }

    boolean closed() { return closed; }

    @Override public void close() {
        if (closed) return;
        run(() -> { out.close(); return null; }, stallMillis);
        run(() -> {
            if (encoder.waitFor() != 0) throw new IllegalStateException("ffmpeg returned "+encoder.exitValue());
            return null;
        }, TimeUnit.MINUTES.toMillis(5));
        closed = true;
    }
}
