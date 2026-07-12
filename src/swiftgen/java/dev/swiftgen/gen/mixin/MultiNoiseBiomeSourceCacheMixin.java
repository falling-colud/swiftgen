package dev.swiftgen.gen.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;
import dev.swiftgen.gen.ClimatePointCache;

/**
 * Memoizes {@code MultiNoiseBiomeSource.getNoiseBiome(x, y, z, sampler)} per thread. The result is a pure
 * function of (source, sampler, quart position), so this is seed-parity-safe; what it saves is re-running the
 * whole climate density-function stack per probe on the raw {@code RandomState.sampler()} path - structure
 * placement checks, carver biome lookups, {@code /locate}, explorer maps and the world-spawn search all go
 * through here. (The per-chunk biome fill uses a chunk-local sampler that vanilla already caches; the two-slot
 * design in {@link ClimatePointCache} keeps that identity from evicting the long-lived one.)
 *
 * <p>On a cache hit the HEAD inject returns early, which skips the body's RETURN - so the store inject only
 * ever runs for genuine misses.</p>
 */
@Mixin(MultiNoiseBiomeSource.class)
public abstract class MultiNoiseBiomeSourceCacheMixin {

    @Inject(
        method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
        at = @At("HEAD"),
        cancellable = true)
    @SuppressWarnings("unchecked")
    private void swiftgen$cachedNoiseBiome(final int x, final int y, final int z, final Climate.Sampler sampler,
                                           final CallbackInfoReturnable<Holder<Biome>> cir) {
        GenMetrics.armedClimateCache = true;
        if (!SwiftgenConfig.climateCacheEnabled())
            return;
        final Object hit = ClimatePointCache.find(this, sampler, x, y, z);
        if (hit != null)
            cir.setReturnValue((Holder<Biome>) hit);
    }

    @Inject(
        method = "getNoiseBiome(IIILnet/minecraft/world/level/biome/Climate$Sampler;)Lnet/minecraft/core/Holder;",
        at = @At("RETURN"))
    private void swiftgen$storeNoiseBiome(final int x, final int y, final int z, final Climate.Sampler sampler,
                                          final CallbackInfoReturnable<Holder<Biome>> cir) {
        if (SwiftgenConfig.climateCacheEnabled())
            ClimatePointCache.store(this, sampler, x, y, z, cir.getReturnValue());
    }
}
