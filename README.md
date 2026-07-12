# Swiftgen

**Faster chunk generation — same exact blocks.** *(NeoForge 1.21.1)*

Speeds up world generation, vanilla and especially ReTerraForged, without changing a single block.
It caches pure biome/climate lookups and batches bookkeeping, so generated chunks come out
bit-identical to what you'd get without it — with any combination of its switches. A big win for
expensive worldgen and large datapacks; check the timings with `/swiftgen stats`.

## Building

Requires JDK 21 (Gradle auto-provisions the toolchain).

```bash
./gradlew swiftgenJar     # builds the jar -> build/libs/swiftgen-<version>.jar
./gradlew runClient    # launches a dev client (put bridged mods in run/mods/)
```

The mods this bridges are compile-only and **not** bundled — they're provided at runtime by your modpack.
To build, drop the matching jars into `libs/` (see [libs/README.md](libs/README.md)); they are gitignored
and never redistributed here.

## Compatibility model

Every patch **self-gates**: it activates only when the mods it bridges are installed, and stays dormant
(and harmless) otherwise. Safe to keep loaded with any subset of the target mods.

## License

[MIT](LICENSE) © leon.raineri
