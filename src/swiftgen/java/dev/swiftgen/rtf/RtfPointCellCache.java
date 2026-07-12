package dev.swiftgen.rtf;

import it.unimi.dsi.fastutil.HashCommon;

import raccoonman.reterraforged.world.worldgen.cell.Cell;
import raccoonman.reterraforged.world.worldgen.cell.heightmap.WorldLookup;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * Per-thread, direct-mapped cell cache for ReTerraForged's <b>point</b> lookups (the
 * {@code CellSampler.compute} path used by structure placement probes, {@code /locate}, explorer maps and the
 * spawn search - NOT the per-chunk tile path, which RTF already caches well).
 *
 * <p>Why this wins: RTF's own {@code CellSampler.Cache2d} remembers only the SINGLE last position per thread;
 * every other probe runs {@code WorldLookup.applyCell}, which - when the tile cache has no tile there, the
 * common case for scattered placement probes - evaluates the full terrain stack (continents, rivers, terrain
 * regions, climate) for that one point. Structure ring scans and spawn searches probe hundreds of nearby
 * positions repeatedly; widening the memo from 1 slot to N makes those revisits free.</p>
 *
 * <p>Correctness: positions are snapped to quart origin exactly like {@code Cache2d} does, and cells are
 * computed by the same {@code applyCell(cell, x, z, applyClimate=true)} call RTF's own compute path uses, so a
 * cached cell is bit-identical to what RTF would recompute. Cells are keyed per {@link WorldLookup} instance
 * (one per generator context/dimension); a lookup change rebinds and clears the cache.</p>
 *
 * <p>This class references ReTerraForged types (compile-time stubs; real classes at runtime) and is only ever
 * loaded from the gated {@code CellSamplerCacheMixin}, i.e. when ReTerraForged is installed.</p>
 */
public final class RtfPointCellCache {

    private static final ThreadLocal<RtfPointCellCache> TL = ThreadLocal.withInitial(RtfPointCellCache::new);

    /** Flush counters to the shared adders every N operations to keep the hot path contention-free. */
    private static final int FLUSH_EVERY = 1024;

    private WorldLookup boundLookup;
    private long[] keys;
    private Cell[] cells;
    private int mask;
    private int localHits;
    private int localMisses;
    private int opsSinceFlush;

    /**
     * @return the cell for the quart-snapped position, from cache or freshly computed via RTF's own lookup.
     *         The returned cell is only valid until this thread's next call (callers read one field and drop it,
     *         mirroring RTF's own Cache2d contract).
     */
    public static Cell get(final WorldLookup lookup, final int blockX, final int blockZ) {
        return TL.get().lookup(lookup, blockX, blockZ);
    }

    private Cell lookup(final WorldLookup lookup, final int blockX, final int blockZ) {
        if (this.boundLookup != lookup)
            this.rebind(lookup);

        // Same quart snap as RTF's Cache2d (QuartPos.toBlock(QuartPos.fromBlock(v)) == v & ~3).
        final int qx = blockX & ~3;
        final int qz = blockZ & ~3;
        final long key = ((long) qx << 32) | (qz & 0xFFFFFFFFL);
        final int idx = (int) HashCommon.mix(key) & this.mask;

        Cell cell = this.cells[idx];
        if (cell != null && this.keys[idx] == key) {
            this.localHits++;
        } else {
            if (cell == null) {
                cell = new Cell();
                this.cells[idx] = cell;
            }
            // applyClimate=true always: RTF's compute path passes true here too, and a climate-bearing cell
            // satisfies every reader.
            lookup.applyCell(cell.reset(), qx, qz, true);
            this.keys[idx] = key;
            this.localMisses++;
        }

        if (++this.opsSinceFlush >= FLUSH_EVERY)
            this.flush();
        return cell;
    }

    private void rebind(final WorldLookup lookup) {
        final int size = 1 << SwiftgenConfig.rtfCellCacheSizePow2();
        if (this.keys == null || this.keys.length != size) {
            this.keys = new long[size];
            this.cells = new Cell[size];
            this.mask = size - 1;
        } else {
            java.util.Arrays.fill(this.cells, null); // cheap invalidation; keys become don't-cares
        }
        this.boundLookup = lookup;
    }

    private void flush() {
        GenMetrics.RTF_CELL_HITS.add(this.localHits);
        GenMetrics.RTF_CELL_MISSES.add(this.localMisses);
        this.localHits = 0;
        this.localMisses = 0;
        this.opsSinceFlush = 0;
    }

    private RtfPointCellCache() {}
}
