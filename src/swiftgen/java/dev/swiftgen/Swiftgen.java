package dev.swiftgen;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import dev.swiftgen.command.SwiftgenCommand;
import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * <b>Swiftgen</b> &mdash; chunk generation performance. Every optimization is seed-parity-safe (generated
 * chunks are bit-identical to vanilla with any combination of switches):
 *
 * <ul>
 *   <li><b>Climate point cache</b> &mdash; memoizes biome point samples on the raw {@code RandomState} sampler
 *       path (structure placement, /locate, explorer maps, spawn search), which vanilla re-evaluates through
 *       the whole climate density-function stack per probe.</li>
 *   <li><b>Region access fast path</b> &mdash; one-slot chunk cache per {@code WorldGenRegion} for the millions
 *       of block reads/writes during feature placement.</li>
 *   <li><b>Batched heightmap priming</b> &mdash; replaces the two per-block worldgen-heightmap updates during
 *       the noise fill with one batched prime after it.</li>
 *   <li><b>ReTerraForged accelerator</b> &mdash; multi-slot per-thread cell cache for RTF's expensive point
 *       lookups (its own memo keeps just one cell); active only when RTF is installed.</li>
 *   <li><b>Diagnostics</b> &mdash; {@code /swiftgen stats} prints stage timings, cache hit rates, generation
 *       rate and hook health, so the speedup is measurable instead of taken on faith.</li>
 * </ul>
 */
@Mod(Swiftgen.MOD_ID)
public final class Swiftgen {

    public static final String MOD_ID = "swiftgen";
    public static final Logger LOGGER = LogUtils.getLogger();

    /** 10s cadence for the optional generation-rate log line. */
    private static final int RATE_LOG_TICKS = 200;
    private static int tickCounter;
    private static long lastLoggedChunks = -1;

    public Swiftgen(final IEventBus modBus, final ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SwiftgenConfig.COMMON_SPEC);
        NeoForge.EVENT_BUS.addListener(Swiftgen::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(Swiftgen::onServerTick);
        LOGGER.info("[Swiftgen] loaded.");
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        SwiftgenCommand.register(event.getDispatcher());
    }

    private static void onServerTick(final ServerTickEvent.Post event) {
        if (!SwiftgenConfig.logGenRate() || ++tickCounter < RATE_LOG_TICKS)
            return;
        tickCounter = 0;
        final long total = GenMetrics.CHUNKS_GENERATED.sum();
        final double rate = GenMetrics.rollRate(System.currentTimeMillis());
        if (rate > 0 && total != lastLoggedChunks)
            LOGGER.info("[Swiftgen] generating {} chunks/min ({} total this session)", String.format("%.0f", rate), total);
        lastLoggedChunks = total;
    }
}
