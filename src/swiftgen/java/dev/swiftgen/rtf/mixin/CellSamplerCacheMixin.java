package dev.swiftgen.rtf.mixin;

import java.util.function.Supplier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.level.levelgen.DensityFunction;

import raccoonman.reterraforged.world.worldgen.cell.Cell;
import raccoonman.reterraforged.world.worldgen.cell.heightmap.WorldLookup;
import raccoonman.reterraforged.world.worldgen.densityfunction.CellSampler;

import dev.swiftgen.core.GenMetrics;
import dev.swiftgen.core.SwiftgenConfig;
import dev.swiftgen.rtf.RtfPointCellCache;

/**
 * Widens ReTerraForged's single-slot point-lookup memo to a multi-slot per-thread cell cache (see
 * {@link RtfPointCellCache}). Injects at the head of {@code CellSampler.compute} - the path taken by structure
 * placement probes, {@code /locate}, explorer maps and spawn search - and serves the requested field from the
 * cached cell. On any miss the cell is computed by RTF's OWN {@code WorldLookup.applyCell}, so values are
 * exactly what RTF would produce.
 *
 * <p>String-targeted (compile-time stubs only, no ReTerraForged dependency) and gated on {@code reterraforged}
 * by {@link dev.swiftgen.rtf.RtfMixinPlugin}. Coexists with Better Simple Clouds' early-sampling crash guard on
 * the same method: if RTF's deferred lookup is not ready yet we bail WITHOUT cancelling, leaving the original
 * behavior (and BSC's guard, when installed) in charge.</p>
 */
@Mixin(targets = "raccoonman.reterraforged.world.worldgen.densityfunction.CellSampler", remap = false)
public abstract class CellSamplerCacheMixin {

    @Shadow @Final private Supplier<?> deferredLookup;
    @Shadow @Final private CellSampler.Field field;

    @Inject(method = "compute", at = @At("HEAD"), cancellable = true)
    private void swiftgen$cachedCompute(final DensityFunction.FunctionContext ctx,
                                        final CallbackInfoReturnable<Double> cir) {
        GenMetrics.armedRtfCellCache = true;
        if (!SwiftgenConfig.rtfPointCellCache())
            return;

        final Object lookupObj;
        try {
            lookupObj = this.deferredLookup.get();
        } catch (final Throwable t) {
            return; // worldgen context not initialized yet - let the vanilla path (and BSC's guard) handle it
        }
        if (!(lookupObj instanceof WorldLookup lookup))
            return;

        try {
            final Cell cell = RtfPointCellCache.get(lookup, ctx.blockX(), ctx.blockZ());
            cir.setReturnValue((double) this.field.read(cell, lookup.getHeightmap()));
        } catch (final Throwable t) {
            // degrade to RTF's own path on any surprise (e.g. an RTF update reshaping internals)
        }
    }
}
