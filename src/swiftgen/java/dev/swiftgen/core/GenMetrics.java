package dev.swiftgen.core;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Lock-free generation metrics, filled in by Swiftgen's hooks and printed by {@code /swiftgen stats}.
 * Everything is monotonic since the last {@code /swiftgen reset} (or server start); readers only ever see
 * slightly-stale sums, which is fine for diagnostics.
 */
public final class GenMetrics {

    // --- per-stage timings (nanos + completions) ---
    public static final LongAdder NOISE_NANOS = new LongAdder();
    public static final LongAdder NOISE_COUNT = new LongAdder();
    public static final LongAdder SURFACE_NANOS = new LongAdder();
    public static final LongAdder SURFACE_COUNT = new LongAdder();
    public static final LongAdder DECORATE_NANOS = new LongAdder();
    public static final LongAdder DECORATE_COUNT = new LongAdder();

    // --- cache effectiveness ---
    public static final LongAdder CLIMATE_HITS = new LongAdder();
    public static final LongAdder CLIMATE_MISSES = new LongAdder();
    public static final LongAdder REGION_HITS = new LongAdder();
    public static final LongAdder REGION_MISSES = new LongAdder();
    public static final LongAdder RTF_CELL_HITS = new LongAdder();
    public static final LongAdder RTF_CELL_MISSES = new LongAdder();

    // --- generation rate (noise-stage completions; cheap enough to always track) ---
    public static final LongAdder CHUNKS_GENERATED = new LongAdder();
    private static final AtomicLong RATE_WINDOW_START_MS = new AtomicLong(0);
    private static final AtomicLong RATE_WINDOW_START_COUNT = new AtomicLong(0);

    /** Which hooks actually armed (surfaced in /swiftgen stats so a silent mixin miss is visible). */
    public static volatile boolean armedNoiseFill;
    public static volatile boolean armedSurface;
    public static volatile boolean armedDecorate;
    public static volatile boolean armedClimateCache;
    public static volatile boolean armedRegionCache;
    public static volatile boolean armedRtfCellCache;

    /**
     * Rolls the rate window and returns chunks/min over the closed window, or -1 if the window was empty.
     * Called from the 10s logger and from /swiftgen stats.
     */
    public static double rollRate(final long nowMs) {
        final long startMs = RATE_WINDOW_START_MS.getAndSet(nowMs);
        final long startCount = RATE_WINDOW_START_COUNT.getAndSet(CHUNKS_GENERATED.sum());
        if (startMs == 0)
            return -1.0;
        final long chunks = CHUNKS_GENERATED.sum() - startCount;
        final double minutes = (nowMs - startMs) / 60000.0;
        return minutes <= 0 || chunks == 0 ? -1.0 : chunks / minutes;
    }

    public static void reset() {
        NOISE_NANOS.reset();   NOISE_COUNT.reset();
        SURFACE_NANOS.reset(); SURFACE_COUNT.reset();
        DECORATE_NANOS.reset();DECORATE_COUNT.reset();
        CLIMATE_HITS.reset();  CLIMATE_MISSES.reset();
        REGION_HITS.reset();   REGION_MISSES.reset();
        RTF_CELL_HITS.reset(); RTF_CELL_MISSES.reset();
        CHUNKS_GENERATED.reset();
        RATE_WINDOW_START_MS.set(0);
        RATE_WINDOW_START_COUNT.set(0);
    }

    /** Human-readable stats lines for /swiftgen stats. */
    public static List<String> report() {
        final List<String> out = new ArrayList<>();
        out.add(stage("noise fill", NOISE_NANOS, NOISE_COUNT, armedNoiseFill));
        out.add(stage("surface", SURFACE_NANOS, SURFACE_COUNT, armedSurface));
        out.add(stage("decoration", DECORATE_NANOS, DECORATE_COUNT, armedDecorate));
        out.add(cache("climate point cache", CLIMATE_HITS, CLIMATE_MISSES, armedClimateCache));
        out.add(cache("region chunk cache", REGION_HITS, REGION_MISSES, armedRegionCache));
        out.add(cache("RTF cell cache", RTF_CELL_HITS, RTF_CELL_MISSES, armedRtfCellCache));
        out.add(String.format("chunks generated: %,d", CHUNKS_GENERATED.sum()));
        return out;
    }

    private static String stage(final String name, final LongAdder nanos, final LongAdder count, final boolean armed) {
        final long n = count.sum();
        if (!armed)
            return name + ": hook not armed yet";
        if (n == 0)
            return name + ": no chunks yet";
        return String.format("%s: %.2f ms/chunk over %,d chunks", name, nanos.sum() / 1.0e6 / n, n);
    }

    private static String cache(final String name, final LongAdder hits, final LongAdder misses, final boolean armed) {
        final long h = hits.sum(), m = misses.sum();
        if (!armed)
            return name + ": inactive";
        if (h + m == 0)
            return name + ": no samples yet";
        return String.format("%s: %.1f%% hits (%,d of %,d)", name, 100.0 * h / (h + m), h, h + m);
    }

    private GenMetrics() {}
}
