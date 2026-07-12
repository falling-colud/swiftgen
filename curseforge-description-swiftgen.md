# Swiftgen

**Faster chunk generation without changing a single block.** Swiftgen accelerates world generation on NeoForge 1.21.1 — vanilla noise worlds and, especially, **ReTerraForged** worlds — while staying strictly **seed-parity-safe**: with any combination of its switches, generated chunks are bit-identical to what you'd get without the mod. It only memoizes pure functions and batches bookkeeping; it never reorders or alters worldgen math.

## What it speeds up

### Climate point cache
Biome point samples on the raw sampler path — **structure placement checks, carver biome lookups, `/locate`, explorer maps, the world-spawn search** — re-evaluate the entire climate density-function stack per probe in vanilla. Swiftgen memoizes the result per generation thread (a biome at a position is a pure function of the seed). Modest win for vanilla stacks; large win for expensive ones like ReTerraForged or big datapacks.

### Region block-access fast path
Feature placement performs millions of `getBlockState`/`setBlock` calls, each re-resolving its chunk through the region's dependency checks. Regions hammer one chunk at a time, so a one-slot memo skips nearly all of that resolution. (Regions are single-threaded; the holder set is fixed for a region's lifetime — same arguments, same chunk, memo just returns what resolution would.)

### Batched heightmap priming
The noise fill calls `Heightmap.update` **twice per placed block** — branchy virtual calls in the hottest loop of worldgen. Swiftgen skips both and primes both worldgen heightmaps in one descending scan right after the fill. Nothing reads them mid-fill, and the primed end state is identical.

### ReTerraForged accelerator *(active only when RTF is installed)*
RTF's point lookups keep a **single-slot** memo per thread; every other probe runs its full terrain stack — continents, rivers, terrain regions, climate — for that one point. That's why structure placement, `/locate` and world creation crawl on RTF worlds. Swiftgen widens the memo to a **multi-slot per-thread cell cache** (4096 cells by default), computed by **RTF's own lookup code** — values are exactly what RTF would produce, they just stop being recomputed hundreds of times. Coexists with Better Simple Clouds' RTF crash guard on the same method.

## Measure it: `/swiftgen stats`
Swiftgen refuses to be taken on faith. `/swiftgen stats` (permission level 2) prints:

- **ms/chunk** for the noise, surface and decoration stages
- **cache hit rates** for the climate cache, region memo and RTF cell cache
- **chunks/min** generation rate and total chunks generated
- **hook health** — any hook that silently failed to arm says so

`/swiftgen reset` zeroes the counters (e.g. right before a pre-generation run you want to A/B). There's also an optional 10-second `chunks/min` log line for elytra flights and pregen (`diagnostics.logGenRate`).

## Configuration
Every optimization has its own switch in `swiftgen-common.toml` (or Mods → Swiftgen → Config). Everything defaults ON except the rate logger; cache sizes are tunable. Runs on both sides — integrated and dedicated servers. (No Sodium video page on purpose: these aren't video options.)

*NeoForge 1.21.1, both sides. ReTerraForged optional.*
