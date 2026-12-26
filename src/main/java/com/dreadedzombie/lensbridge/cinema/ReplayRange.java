package com.dreadedzombie.lensbridge.cinema;

/** Source samples use the recording rate, independent of the delivery frame rate. */
public record ReplayRange(int frames, int fps, int start, boolean backwards, boolean preview) {
    public ReplayRange {
        if (frames < 2 || frames > 720 || fps < 1 || fps > 60 || start < 0 || start >= frames)
            throw new IllegalArgumentException("Choose an in point inside this replay.");
    }

    public int index(double time) {
        if (!Double.isFinite(time) || time < 0 || time > 300) throw new IllegalArgumentException("Invalid replay time");
        int step = (int)Math.floor(time * fps + 1e-7);
        int index = start + (backwards ? -step : step);
        // A monitor may show the inclusive end key. Exports must fit completely.
        if (!preview && (index < 0 || index >= frames))
            throw new IllegalArgumentException("Outside this replay. Adjust the in point or shorten the edit.");
        return Math.clamp(index, 0, frames - 1);
    }
}
