package dev.swiftgen.gen.mixin;

import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;

/**
 * One-slot chunk memo for {@code WorldGenRegion.getChunk(x, z, status, require)}. Every
 * {@code getBlockState}/{@code setBlock}/{@code getFluidState} during feature placement re-resolves its chunk
 * through chessboard-distance/dependency checks; features overwhelmingly hammer one chunk at a time, so a
 * same-args memo skips nearly all of it. Seed-parity-safe: within one region's lifetime the holder set is
 * fixed and pinned by the scheduler, so identical arguments always resolve to the identical chunk - the memo
 * only returns what the resolution just returned. Regions are used single-threaded (plain fields). Keyed on
 * the status object too, so mixed-status callers (structures) can never cross-contaminate.
 */
@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionCacheMixin {

    @Unique private ChunkAccess swiftgen$lastChunk;
    @Unique private int swiftgen$lastX = Integer.MIN_VALUE;
    @Unique private int swiftgen$lastZ = Integer.MIN_VALUE;
    @Unique private ChunkStatus swiftgen$lastStatus;

    @Inject(
        method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
        at = @At("HEAD"),
        cancellable = true)
    private void swiftgen$memoHit(final int x, final int z, final ChunkStatus chunkStatus, final boolean requireChunk,
                                  final CallbackInfoReturnable<ChunkAccess> cir) {
        GenMetrics.armedRegionCache = true;
        if (this.swiftgen$lastChunk != null && x == this.swiftgen$lastX && z == this.swiftgen$lastZ
            && chunkStatus == this.swiftgen$lastStatus && SwiftgenConfig.regionCacheEnabled()) {
            GenMetrics.REGION_HITS.increment();
            cir.setReturnValue(this.swiftgen$lastChunk);
        }
    }

    @Inject(
        method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;",
        at = @At("RETURN"))
    private void swiftgen$memoStore(final int x, final int z, final ChunkStatus chunkStatus, final boolean requireChunk,
                                    final CallbackInfoReturnable<ChunkAccess> cir) {
        final ChunkAccess result = cir.getReturnValue();
        if (result != null && SwiftgenConfig.regionCacheEnabled()) {
            GenMetrics.REGION_MISSES.increment();
            this.swiftgen$lastChunk = result;
            this.swiftgen$lastX = x;
            this.swiftgen$lastZ = z;
            this.swiftgen$lastStatus = chunkStatus;
        }
    }
}
