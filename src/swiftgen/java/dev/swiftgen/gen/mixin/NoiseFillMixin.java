package dev.swiftgen.gen.mixin;

import java.util.EnumSet;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * Noise-fill stage hooks:
 *
 * <ul>
 *   <li><b>Batched heightmap priming</b> - {@code doFill} calls {@code Heightmap.update} twice per placed
 *       block (branchy virtual calls in the hottest worldgen loop). When enabled, both calls are skipped and
 *       both worldgen heightmaps are primed in one descending scan right after the fill; nothing reads them
 *       mid-fill (verified: the fill only touches sections, the aquifer and fluid postprocessing marks), and
 *       {@code primeHeightmaps} produces the identical end state, so this is seed-parity-safe. The skip
 *       decision is latched per chunk at HEAD so a mid-chunk config flip can never leave a chunk unprimed.
 *       {@code @WrapOperation} (not {@code @Redirect}) so another mod hooking the same calls still composes.
 *       ReTerraForged's own hook in this method redirects a different call site ({@code NoiseSettings.height()})
 *       and composes fine.</li>
 *   <li><b>Timings</b> - {@code doFill} and the surface stage report ms/chunk to {@code /swiftgen stats};
 *       chunk completions also feed the generation-rate counter (always on, one adder increment).</li>
 * </ul>
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseFillMixin {

    /** Per-thread [startNanos, heightmapsSkipped] for the doFill in flight on this worker. */
    private static final ThreadLocal<long[]> swiftgen$fillState = ThreadLocal.withInitial(() -> new long[2]);
    private static final ThreadLocal<Long> swiftgen$surfaceStart = ThreadLocal.withInitial(() -> 0L);

    @Inject(method = "doFill", at = @At("HEAD"))
    private void swiftgen$fillStart(final Blender blender, final StructureManager structureManager,
                                    final RandomState random, final ChunkAccess chunk,
                                    final int minCellY, final int cellCountY,
                                    final CallbackInfoReturnable<ChunkAccess> cir) {
        GenMetrics.armedNoiseFill = true;
        final long[] state = swiftgen$fillState.get();
        state[0] = SwiftgenConfig.timings() ? System.nanoTime() : 0;
        state[1] = SwiftgenConfig.batchedHeightmaps() ? 1 : 0;
    }

    @WrapOperation(
        method = "doFill",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/Heightmap;update(IIILnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean swiftgen$skipPerBlockHeightmapUpdate(final Heightmap instance, final int x, final int y,
                                                         final int z, final BlockState state,
                                                         final Operation<Boolean> original) {
        if (swiftgen$fillState.get()[1] != 0)
            return false; // doFill ignores the return value; both maps are primed in one pass at TAIL
        return original.call(instance, x, y, z, state);
    }

    @Inject(method = "doFill", at = @At("TAIL"))
    private void swiftgen$fillEnd(final Blender blender, final StructureManager structureManager,
                                  final RandomState random, final ChunkAccess chunk,
                                  final int minCellY, final int cellCountY,
                                  final CallbackInfoReturnable<ChunkAccess> cir) {
        final long[] state = swiftgen$fillState.get();
        if (state[1] != 0)
            Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.OCEAN_FLOOR_WG, Heightmap.Types.WORLD_SURFACE_WG));
        if (state[0] != 0) {
            GenMetrics.NOISE_NANOS.add(System.nanoTime() - state[0]);
            GenMetrics.NOISE_COUNT.increment();
        }
        GenMetrics.CHUNKS_GENERATED.increment();
    }

    @Inject(
        method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
        at = @At("HEAD"))
    private void swiftgen$surfaceStart(final WorldGenRegion level, final StructureManager structureManager,
                                       final RandomState random, final ChunkAccess chunk, final CallbackInfo ci) {
        GenMetrics.armedSurface = true;
        swiftgen$surfaceStart.set(SwiftgenConfig.timings() ? System.nanoTime() : 0L);
    }

    @Inject(
        method = "buildSurface(Lnet/minecraft/server/level/WorldGenRegion;Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/chunk/ChunkAccess;)V",
        at = @At("RETURN"))
    private void swiftgen$surfaceEnd(final WorldGenRegion level, final StructureManager structureManager,
                                     final RandomState random, final ChunkAccess chunk, final CallbackInfo ci) {
        final long start = swiftgen$surfaceStart.get();
        if (start != 0) {
            GenMetrics.SURFACE_NANOS.add(System.nanoTime() - start);
            GenMetrics.SURFACE_COUNT.increment();
        }
    }
}
