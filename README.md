# ModernWorldGeneration

A Minecraft Forge 1.12.2 mod for TopEagleServers, aiming to bring Overworld terrain generation closer to Minecraft Java 1.18 while retaining 1.12.2's existing blocks, items, world height, and bedrock boundaries.

## Goals

- Modern-style biome distribution, with larger and more natural biome regions.
- Dramatic mountain ranges, high peaks, broad valleys, and varied plains.
- Modern-style rivers and coastlines.
- Large, connected 3D cave systems and spacious underground caverns.
- Preserve vanilla 1.12.2 blocks, items, ores, and normal gameplay.
- Keep the vanilla 1.12.2 vertical build range and bedrock floor/ceiling rules unchanged.

## Compatibility and expectations

This is a **new-world generator**. Existing chunks will not be retroactively reshaped. For a consistent result, create a new world after installing the mod. Mixing newly generated terrain with old chunks can create borders or abrupt terrain transitions.

The target is an approximation of the 1.18 generation style, not a byte-for-byte port. Minecraft 1.18 relies on engine and data-generation changes that do not exist in 1.12.2. This mod will recreate the visual and structural feel using 1.12.2-compatible code and blocks.

## Development

- Minecraft: 1.12.2
- Forge: 14.23.5.2860
- Java: 8
- Build system: ForgeGradle 3.x with Gradle 5.6.4

Implemented in source (automated compilation verified; in-game testing still pending):

- A selectable custom world type.
- A deterministic climate-field biome provider using existing 1.12.2 biomes.
- A deterministic 3D terrain-density field with substantially taller, rougher mountain ranges and sharper peaks.
- Rocky overhang shelves extending from steep mountain faces.
- Sparse, irregular floating islands generated consistently across chunk borders.
- More frequent configurable Overworld structures (villages, mineshafts, strongholds, ocean monuments and woodland mansions).
- Custom cave systems are less numerous, longer and wider; surface shafts are less frequent.
- A separate plains-town generator using converted modern-village templates, with a terrain suitability check, terraced building placement, paths, small bridges and villager spawning (first implementation; in-game testing pending).
- A local converter for modern plains-village NBT templates, plus a loader for the converted files.
- An automated GitHub Actions build workflow.

The current terrain system is still an intermediate step, not a complete 1.18 terrain engine. It reshapes vanilla-generated columns, then adds 3D density-based rock formations with irregular cavities and floating-island volumes. Vanilla 1.12.2 still creates the base terrain, caves, ores, and surface materials; the mod adds a second layer of custom cave tunnels. Structure-frequency adjustments currently target configurable Overworld structures only. Nether fortresses and End cities still use their vanilla dimension generators and have not been adjusted.

## Planned implementation

1. [Source added; build/test pending] Register a selectable custom world type.
2. [Source added; build/test pending] Generate large-scale climate fields and broad biome regions using existing 1.12.2 biomes.
3. [First pass added; build/test pending] Add broad rolling terrain and mountain ridges within the existing height limit.
4. [Initial pass added; build/test pending] Improve volumetric mountain shaping, overhang continuity, and deep valleys.
5. Improve modern-style river placement and tune expanded 3D cave carving.
6. Extend structure-frequency controls to scattered-feature structures, Nether fortresses and End cities.
6. Integrate and test 1.12.2-compatible surface rules, ores, lakes, and structures.
7. Compile and test in a Forge 1.12.2 client/server environment; then tune chunk borders, spawn areas, and performance.

## World, underground and village expansion (new first pass)

The current expansion adds:

- Larger cave networks with more tunnel systems, wider passages and large branching chambers.
- Underground lake basins in some low caverns, with occasional vertical water columns that resemble waterfalls.
- More frequent mineshafts, while retaining vanilla underground structure generation.
- Taller mountain ridges and broader forest/roofed-forest regions.
- Larger generated plains-town populations (up to 32 initial villagers), more frequent food-free villager growth, and iron-golem support starting from smaller village populations.
- Natural spawn pack targets of 6 for passive, water and ambient creatures, and 4 for hostile monsters. This changes the registered biome spawn lists globally while the mod is loaded, so it affects natural spawning in all worlds on that modded server/client; spawners are not changed.

All terrain and structure additions are deterministic from the world seed. Existing chunks are not retroactively changed. The new cave water features, larger chambers, town layouts, and mob pack behaviour still require in-game testing for visual quality, chunk-edge consistency, and server performance.

## Modern plains towns (experimental)

The first town-generation implementation is separate from vanilla villages. It only runs in the ModernWorldGeneration world type and only considers plains-biome sites. It checks the generated terrain for a moderate amount of height variation, then lays out converted modern plains houses, workshops, a library, a farm and an animal pen, with a central plaza, paths, small bridges and up to 24 villagers.

To provide the building templates, follow [the local converter instructions](tools/README.md) using a modern Java Edition client JAR. Converted files must be present in `config/modernworldgeneration/village_templates/` on the server. The converter and generator are experimental: exact template compatibility, terrain placement, chunk-generation performance and villager behaviour still need in-game testing. If the templates are missing or insufficient, the town generator safely does nothing; vanilla villages remain enabled.

## Installation (when a release is available)

Install the matching Forge 1.12.2 build on the server and every client that joins, then select the ModernWorldGeneration world type when creating a new world. Do not install this unfinished repository as a playable mod yet.


## Natural stone arches and exposed ores

The Modern world type now creates occasional large stone arches and natural bridges from existing Overworld stone. They are deterministic across chunk borders and use no custom blocks or structure templates. The formations can rise from lower terrain or connect high mountain slopes.

After vanilla population, exposed natural stone in the Overworld has a 15% conversion chance below sea level (Y below 63) and a 5% chance at or above sea level. Ore selection follows vanilla 1.12.2 height restrictions and relative ore weights: high elevations mainly produce coal, while deeper levels can produce iron, gold, redstone, diamond, lapis and biome-restricted emerald. The normal vanilla ore pass is retained.

These generation changes affect newly generated chunks. They need in-game testing for visual quality, ore balance and chunk-generation performance.


### Exposed ore veins

The exposed-stone ore pass groups its target ore blocks into connected veins rather than placing isolated ore blocks. Each vein begins at a source stone block and grows through adjacent exposed stone. Vein sizes use ore-specific vanilla-style ranges (coal 10–17, iron/gold 5–9, redstone/diamond 4–8, lapis 4–7, emerald 1). The source count is estimated from the height-weighted average vein size and adjusted if the actual connected surface yields smaller veins. The 15% below-sea-level and 5% above-sea-level targets are measured separately against exposed stone where at least one normally distributed ore is valid.
