package dev.swiftgen.gen;

import it.unimi.dsi.fastutil.HashCommon;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * Per-thread memo for biome point samples ({@code MultiNoiseBiomeSource.getNoiseBiome}). A biome at a quart
 * position is a pure function of (biome source, sampler, position), so memoizing is seed-parity-safe.
 *
 * <p>Two independently-bound slots per thread: worldgen worker threads interleave two sampler identities -
 * the long-lived {@code RandomState} sampler (structure placement probes, /locate, spawn search; the one worth
 * caching across chunks) and the short-lived per-chunk noise-chunk sampler created for each biome fill. With a
 * single slot the per-chunk sampler would evict the accumulated point cache on every chunk; with two, each
 * identity keeps its own entries (the per-chunk slot simply rebinds per chunk, which costs one array fill).</p>
 *
 * <p>Values are stored as opaque {@code Object}s (they are {@code Holder<Biome>} instances, which are stable
 * registry references) to keep this helper free of Minecraft imports.</p>
 */
public final class ClimatePointCache {

    private static final ThreadLocal<ClimatePointCache> TL = ThreadLocal.withInitial(ClimatePointCache::new);

    private static final int FLUSH_EVERY = 1024;

    private final Slot a = new Slot();
    private final Slot b = new Slot();
    private long stamp;
    private int localHits;
    private int localMisses;
    private int opsSinceFlush;

    /** @return the cached biome holder for this (source, sampler, quart pos), or null on miss. */
    public static Object find(final Object source, final Object sampler, final int x, final int y, final int z) {
        final ClimatePointCache c = TL.get();
        final Slot slot = c.slotFor(source, sampler);
        final long key = key(x, y, z);
        final int idx = (int) HashCommon.mix(key) & slot.mask;
        final Object val = slot.vals[idx];
        if (val != null && slot.keys[idx] == key) {
            c.localHits++;
            if (++c.opsSinceFlush >= FLUSH_EVERY)
                c.flush();
            return val;
        }
        return null;
    }

    /** Stores a freshly computed biome holder for this (source, sampler, quart pos). */
    public static void store(final Object source, final Object sampler, final int x, final int y, final int z, final Object biome) {
        if (biome == null)
            return;
        final ClimatePointCache c = TL.get();
        final Slot slot = c.slotFor(source, sampler);
        final long key = key(x, y, z);
        final int idx = (int) HashCommon.mix(key) & slot.mask;
        slot.keys[idx] = key;
        slot.vals[idx] = biome;
        c.localMisses++;
        if (++c.opsSinceFlush >= FLUSH_EVERY)
            c.flush();
    }

    /**
     * Quart coords fit comfortably: |x|,|z| <= 30M blocks / 4 < 2^23, |y| <= a few thousand blocks / 4 < 2^15.
     */
    private static long key(final int x, final int y, final int z) {
        return ((long) (y & 0xFFFF) << 48) | ((long) (x & 0xFFFFFF) << 24) | (z & 0xFFFFFFL);
    }

    private Slot slotFor(final Object source, final Object sampler) {
        this.stamp++;
        if (this.a.source == source && this.a.sampler == sampler) {
            this.a.lastUse = this.stamp;
            return this.a;
        }
        if (this.b.source == source && this.b.sampler == sampler) {
            this.b.lastUse = this.stamp;
            return this.b;
        }
        final Slot evict = this.a.lastUse <= this.b.lastUse ? this.a : this.b;
        evict.rebind(source, sampler);
        evict.lastUse = this.stamp;
        return evict;
    }

    private void flush() {
        GenMetrics.CLIMATE_HITS.add(this.localHits);
        GenMetrics.CLIMATE_MISSES.add(this.localMisses);
        this.localHits = 0;
        this.localMisses = 0;
        this.opsSinceFlush = 0;
    }

    private static final class Slot {
        Object source;
        Object sampler;
        long[] keys = new long[0];
        Object[] vals = new Object[0];
        int mask = -1;
        long lastUse;

        void rebind(final Object newSource, final Object newSampler) {
            final int size = 1 << SwiftgenConfig.climateCacheSizePow2();
            if (this.keys.length != size) {
                this.keys = new long[size];
                this.vals = new Object[size];
                this.mask = size - 1;
            } else {
                java.util.Arrays.fill(this.vals, null);
            }
            this.source = newSource;
            this.sampler = newSampler;
        }
    }

    private ClimatePointCache() {}
}
