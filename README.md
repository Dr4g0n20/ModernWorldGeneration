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
- A deterministic 3D terrain-density field that creates broad continental elevation, mountain belts, ridges, and smaller volume-dependent surface detail. Its surface profile is applied to vanilla-generated columns, while the normal vertical range is preserved.
- An automated GitHub Actions build workflow.

The current density pass is an intermediate step, not a complete 1.18 terrain engine: it uses a 3D density field to determine the surface profile, but applies that profile by shifting vanilla-generated columns. Vanilla 1.12.2 still creates the base terrain, caves, ores, and surface materials. The next stages will move towards volumetric terrain shaping, then add rivers and larger 3D caves.

## Planned implementation

1. [Source added; build/test pending] Register a selectable custom world type.
2. [Source added; build/test pending] Generate large-scale climate fields and broad biome regions using existing 1.12.2 biomes.
3. [First pass added; build/test pending] Add broad rolling terrain and mountain ridges within the existing height limit.
4. [First density-field pass added; build/test pending] Use a 3D density field for broad terrain profiles, then extend it to volumetric shaping, deep valleys, and smoother transitions.
5. Implement modern-style river placement and expanded 3D cave carving.
6. Integrate and test 1.12.2-compatible surface rules, ores, lakes, and structures.
7. Compile and test in a Forge 1.12.2 client/server environment; then tune chunk borders, spawn areas, and performance.

## Installation (when a release is available)

Install the matching Forge 1.12.2 build on the server and every client that joins, then select the ModernWorldGeneration world type when creating a new world. Do not install this unfinished repository as a playable mod yet.
