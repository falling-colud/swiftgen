package dev.swiftgen.core;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Swiftgen's COMMON config ({@code swiftgen-common.toml}) - chunk generation runs on the (integrated or
 * dedicated) server, so everything lives server-side. Editable in-game from Mods &rarr; Swiftgen &rarr; Config
 * (NeoForge's generated screen) or by hand in the TOML.
 *
 * <p>Every optimization is individually toggleable and <b>seed-parity-safe</b>: with any combination of
 * switches, generated chunks are bit-identical to vanilla (the features below only memoize pure functions or
 * batch bookkeeping - they never reorder or change worldgen math).</p>
 *
 * <p>All accessors guard {@link ModConfigSpec#isLoaded()} and fall back to the default, so worker threads can
 * read them at any time during early server start.</p>
 */
public final class SwiftgenConfig {

    public static final ModConfigSpec COMMON_SPEC;

    private static final String T = "swiftgen.config.";

    public static final int CLIMATE_CACHE_SIZE_POW_DEFAULT = 12; // 4096 entries
    public static final int RTF_CELL_CACHE_SIZE_POW_DEFAULT = 12; // 4096 entries

    // --- climate / biome point sampling ---
    private static final ModConfigSpec.BooleanValue CLIMATE_CACHE_ENABLED;
    private static final ModConfigSpec.IntValue CLIMATE_CACHE_SIZE_POW;

    // --- worldgen region block access ---
    private static final ModConfigSpec.BooleanValue REGION_CACHE_ENABLED;

    // --- noise fill ---
    private static final ModConfigSpec.BooleanValue BATCHED_HEIGHTMAPS;

    // --- ReTerraForged accelerator ---
    private static final ModConfigSpec.BooleanValue RTF_CELL_CACHE_ENABLED;
    private static final ModConfigSpec.IntValue RTF_CELL_CACHE_SIZE_POW;

    // --- diagnostics ---
    private static final ModConfigSpec.BooleanValue TIMINGS;
    private static final ModConfigSpec.BooleanValue LOG_GEN_RATE;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Climate/biome point-sample caching. Point queries through the biome source's raw sampler",
                  "(structure placement checks, /locate, explorer maps, world-spawn search) re-evaluate the whole",
                  "climate density-function stack per probe in vanilla. Swiftgen memoizes the result per position",
                  "(a pure function of the seed), which is a large win with expensive climate stacks such as",
                  "ReTerraForged and a modest one for vanilla. Seed-parity-safe.")
            .translation(T + "section.climateCache")
            .push("climateCache");
        CLIMATE_CACHE_ENABLED = b
            .comment("Cache biome point-sample results per generation thread.")
            .translation(T + "climateCache.enabled")
            .define("enabled", true);
        CLIMATE_CACHE_SIZE_POW = b
            .comment("Cache size as a power of two (12 = 4096 entries, ~64 KB per worker thread).")
            .translation(T + "climateCache.sizePow2")
            .defineInRange("sizePow2", CLIMATE_CACHE_SIZE_POW_DEFAULT, 8, 16);
        b.pop();

        b.comment("WorldGenRegion block-access fast path: feature placement does millions of getBlockState /",
                  "setBlock calls, each re-resolving the target chunk from the region every time. Swiftgen keeps",
                  "a per-region one-slot chunk cache (regions are used single-threaded). Seed-parity-safe.")
            .translation(T + "section.regionAccess")
            .push("regionAccess");
        REGION_CACHE_ENABLED = b
            .comment("Cache the last accessed chunk per WorldGenRegion.")
            .translation(T + "regionAccess.enabled")
            .define("enabled", true);
        b.pop();

        b.comment("Noise-fill stage tweaks.")
            .translation(T + "section.noiseFill")
            .push("noiseFill");
        BATCHED_HEIGHTMAPS = b
            .comment("During the noise fill, skip the two per-block worldgen-heightmap updates and prime both",
                     "heightmaps in one batched pass right after the fill instead (the primed result is identical -",
                     "nothing reads them mid-fill). Removes two branchy virtual calls per placed block.",
                     "Seed-parity-safe.")
            .translation(T + "noiseFill.batchedHeightmaps")
            .define("batchedHeightmaps", true);
        b.pop();

        b.comment("ReTerraForged accelerator (only active when ReTerraForged is installed). RTF's point lookups",
                  "(structure placement, /locate, explorer maps, spawn search) keep only the SINGLE last cell per",
                  "thread and otherwise recompute its full terrain stack (continents, rivers, terrain regions) per",
                  "probe. Swiftgen widens that to a multi-slot per-thread cell cache. Uses RTF's own lookup code -",
                  "values are exactly what RTF would compute.")
            .translation(T + "section.reterraforged")
            .push("reterraforged");
        RTF_CELL_CACHE_ENABLED = b
            .comment("Multi-slot cell cache for ReTerraForged point lookups.")
            .translation(T + "reterraforged.pointCellCache")
            .define("pointCellCache", true);
        RTF_CELL_CACHE_SIZE_POW = b
            .comment("Cell cache size as a power of two (12 = 4096 cells, ~1 MB per worker thread).")
            .translation(T + "reterraforged.cellCacheSizePow2")
            .defineInRange("cellCacheSizePow2", RTF_CELL_CACHE_SIZE_POW_DEFAULT, 8, 15);
        b.pop();

        b.comment("Diagnostics: /swiftgen stats prints stage timings, cache hit rates and generation rate.")
            .translation(T + "section.diagnostics")
            .push("diagnostics");
        TIMINGS = b
            .comment("Collect per-stage timings (noise fill, surface, decoration). Two System.nanoTime() calls",
                     "per stage per chunk - negligible; disable only for absolute-minimum overhead.")
            .translation(T + "diagnostics.timings")
            .define("timings", true);
        LOG_GEN_RATE = b
            .comment("Log a 'chunks/min' line every 10 seconds while chunks are being generated (handy while",
                     "verifying the speedup during pre-generation or elytra flights).")
            .translation(T + "diagnostics.logGenRate")
            .define("logGenRate", false);
        b.pop();

        COMMON_SPEC = b.build();
    }

    private static boolean get(final ModConfigSpec.BooleanValue v, final boolean dflt) {
        return COMMON_SPEC.isLoaded() ? v.get() : dflt;
    }

    private static int get(final ModConfigSpec.IntValue v, final int dflt) {
        return COMMON_SPEC.isLoaded() ? v.get() : dflt;
    }

    public static boolean climateCacheEnabled()   { return get(CLIMATE_CACHE_ENABLED, true); }
    public static int climateCacheSizePow2()      { return get(CLIMATE_CACHE_SIZE_POW, CLIMATE_CACHE_SIZE_POW_DEFAULT); }
    public static boolean regionCacheEnabled()    { return get(REGION_CACHE_ENABLED, true); }
    public static boolean batchedHeightmaps()     { return get(BATCHED_HEIGHTMAPS, true); }
    public static boolean rtfPointCellCache()     { return get(RTF_CELL_CACHE_ENABLED, true); }
    public static int rtfCellCacheSizePow2()      { return get(RTF_CELL_CACHE_SIZE_POW, RTF_CELL_CACHE_SIZE_POW_DEFAULT); }
    public static boolean timings()               { return get(TIMINGS, true); }
    public static boolean logGenRate()            { return get(LOG_GEN_RATE, false); }

    private SwiftgenConfig() {}
}
