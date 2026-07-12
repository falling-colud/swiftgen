package dev.swiftgen.gen.mixin;

import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * Times the feature-decoration stage (usually the second-biggest slice after noise, and the one modded
 * feature packs inflate) for {@code /swiftgen stats}. Pure observation - two nanoTime calls per chunk.
 */
@Mixin(ChunkGenerator.class)
public abstract class ChunkDecorationTimingMixin {

    private static final ThreadLocal<Long> swiftgen$decorateStart = ThreadLocal.withInitial(() -> 0L);

    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"))
    private void swiftgen$decorateStart(final WorldGenLevel level, final ChunkAccess chunk,
                                        final StructureManager structureManager, final CallbackInfo ci) {
        GenMetrics.armedDecorate = true;
        swiftgen$decorateStart.set(SwiftgenConfig.timings() ? System.nanoTime() : 0L);
    }

    @Inject(method = "applyBiomeDecoration", at = @At("RETURN"))
    private void swiftgen$decorateEnd(final WorldGenLevel level, final ChunkAccess chunk,
                                      final StructureManager structureManager, final CallbackInfo ci) {
        final long start = swiftgen$decorateStart.get();
        if (start != 0) {
            GenMetrics.DECORATE_NANOS.add(System.nanoTime() - start);
            GenMetrics.DECORATE_COUNT.increment();
        }
    }
}
