import com.dreadedzombie.lensbridge.cinema.ReplayRange;

/** Run after building with java -cp build/classes/java/main tools/ReplayCheck.java. */
class ReplayCheck {
    static void expect(int actual, int expected) {
        if (actual != expected) throw new AssertionError(actual + " != " + expected);
    }
    static void reject(Runnable test) {
        try { test.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid replay accepted");
    }
    public static void main(String[] args) {
        int samples = 0;
        for (int source = 1; source <= 60; source++) {
            var forward = new ReplayRange(4*source, source, 0, false, false);
            var reverse = new ReplayRange(4*source, source, 4*source-1, true, false);
            for (int fps = 1; fps <= 60; fps++) {
                for (int f = 0; f < 4*fps; f++) {
                    expect(forward.index((double)f/fps), f*source/fps);
                    expect(reverse.index((double)f/fps), 4*source-1-f*source/fps);
                    samples += 2;
                }
            }
            reject(() -> forward.index(4));
            reject(() -> reverse.index(4));
        }
        var trim = new ReplayRange(96, 24, 51, false, false);
        expect(trim.index(44.0/24), 95);
        expect(trim.index(0), 51);
        expect(new ReplayRange(96, 24, 51, false, true).index(4), 95);
        expect(new ReplayRange(96, 24, 51, true, true).index(4), 0);
        reject(() -> trim.index(45.0/24));
        reject(() -> trim.index(Double.NaN));
        reject(() -> trim.index(-0.1));
        reject(() -> new ReplayRange(96, 24, 96, false, true));
        reject(() -> new ReplayRange(96, 24, -1, true, true));
        System.out.println("Replay passed " + samples + " source samples, trims and range checks");
    }
}
