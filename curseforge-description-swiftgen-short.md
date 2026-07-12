# Swiftgen — short

**Faster chunk generation — same exact blocks.** *(NeoForge 1.21.1)*

Speeds up world generation, vanilla and especially ReTerraForged, without changing a single block.
It caches pure biome/climate lookups and batches bookkeeping, so generated chunks come out
bit-identical to what you'd get without it — with any combination of its switches. A big win for
expensive worldgen and large datapacks; check the timings with `/swiftgen stats`.
