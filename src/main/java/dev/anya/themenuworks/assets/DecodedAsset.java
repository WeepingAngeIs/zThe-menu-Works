package dev.anya.themenuworks.assets;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owned, fully composited ARGB frames. No Minecraft or graphics context is touched by the decoder.
 * The caller must close this object when replacing an asset. Pixel arrays are read-only and must
 * not be retained after close. A renderer should reuse one GPU texture for an animation.
 */
public final class DecodedAsset implements AutoCloseable {
    public record Frame(int[] pixels, int delayMillis) {
        public Frame {
            Objects.requireNonNull(pixels, "pixels");
            if (delayMillis < 1) throw new IllegalArgumentException("Non-positive frame delay");
        }
    }

    private final int width;
    private final int height;
    private final long residentBytes;
    private final long durationMillis;
    private final int totalPasses;
    private final Runnable release;
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile List<Frame> frames;

    DecodedAsset(int width, int height, List<Frame> frames, int totalPasses, Runnable release) {
        if (width < 1 || height < 1 || frames.isEmpty() || totalPasses < 0) {
            throw new IllegalArgumentException("Invalid decoded asset");
        }
        this.width = width;
        this.height = height;
        this.frames = List.copyOf(frames);
        this.totalPasses = totalPasses;
        this.release = Objects.requireNonNull(release, "release");
        long length = 0;
        for (Frame frame : frames) {
            if (frame.pixels().length != Math.multiplyExact(width, height)) {
                throw new IllegalArgumentException("Frame size does not match its canvas");
            }
            length = Math.addExact(length, frame.delayMillis());
        }
        this.durationMillis = length;
        this.residentBytes = Math.multiplyExact(Math.multiplyExact((long) width, height), 4L * frames.size());
    }

    public int width() { return width; }
    public int height() { return height; }
    public int frameCount() { return openFrames().size(); }
    public Frame frame(int index) { return openFrames().get(index); }
    public long durationMillis() { return durationMillis; }
    public long residentBytes() { return residentBytes; }
    /** 0 means the GIF explicitly requests infinite playback; otherwise includes its first pass. */
    public int totalPasses() { return totalPasses; }
    public boolean isClosed() { return closed.get(); }

    /** Delay-aware, allocation-free frame selection. Negative elapsed time is treated as zero. */
    public int frameIndex(long elapsedMillis) {
        List<Frame> current = openFrames();
        long elapsed = Math.max(0, elapsedMillis);
        if (totalPasses > 0 && elapsed / durationMillis >= totalPasses) return current.size() - 1;
        long position = elapsed % durationMillis;
        for (int index = 0; index < current.size(); index++) {
            int delay = current.get(index).delayMillis();
            if (position < delay) return index;
            position -= delay;
        }
        return current.size() - 1;
    }

    private List<Frame> openFrames() {
        if (closed.get()) throw new IllegalStateException("Asset has been closed");
        return frames;
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            frames = List.of();
            release.run();
        }
    }
}
