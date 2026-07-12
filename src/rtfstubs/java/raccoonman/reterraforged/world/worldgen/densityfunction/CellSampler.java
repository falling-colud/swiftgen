package raccoonman.reterraforged.world.worldgen.densityfunction;

import raccoonman.reterraforged.world.worldgen.cell.Cell;
import raccoonman.reterraforged.world.worldgen.cell.heightmap.Heightmap;

/**
 * COMPILE-TIME STUB of ReTerraForged's {@code CellSampler} (1.21.1 branch), present only so the nested
 * {@code Field} type can be referenced from Swiftgen at compile time. The real {@code CellSampler} is a record
 * and {@code Field} is a nested enum; only the binary names and the {@code read} descriptor matter for the
 * call site, and those match. See {@link Cell} for the stub policy.
 */
public class CellSampler {

    private CellSampler() {
        // stub - never instantiated
    }

    /**
     * Stub of the real nested enum {@code CellSampler$Field}. The real {@code read} is
     * {@code public abstract float read(Cell cell, Heightmap heightmap)}; a virtual call compiled against this
     * stub resolves identically on the real enum constants.
     */
    public static class Field {

        private Field() {
            // stub - never instantiated
        }

        public float read(final Cell cell, final Heightmap heightmap) {
            throw new AssertionError("compile-time stub");
        }
    }
}
