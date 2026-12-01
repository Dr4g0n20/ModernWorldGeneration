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
- Build system: ForgeGradle 2.3

The first development milestone is now committed: a selectable custom world type and a deterministic, climate-field biome provider that creates much larger biome regions than the default 1.12.2 layout. The chunk terrain still uses the vanilla 1.12.2 generator at this stage, so modern mountain shapes, rivers, and 3D caves are not implemented yet. This is source code in development, not a tested playable release.

## Planned implementation

1. [Implemented, not yet compiled/tested] Register a selectable custom world type.
2. [Implemented, not yet compiled/tested] Generate large-scale climate fields and broad biome regions using existing 1.12.2 biomes.
3. Implement 1.18-inspired terrain density/noise for mountains, valleys, lowlands, and coastlines.
4. Implement modern-style river placement and 3D cave carving.
5. Integrate 1.12.2-compatible surface rules, ores, lakes, and structures.
6. Compile and test in a Forge 1.12.2 client/server environment; then tune chunk borders, spawn areas, and performance.

## Installation (when a release is available)

Install the matching Forge 1.12.2 build on the server and every client that joins, then select the ModernWorldGeneration world type when creating a new world. Do not install this unfinished repository as a playable mod yet.
