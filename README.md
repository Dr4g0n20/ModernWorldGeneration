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

The initial repository setup is in place. The custom biome provider, terrain noise, chunk generator, and cave carver still need to be implemented and tested.

## Planned implementation

1. Register a selectable custom world type so users can choose the generator when creating a world.
2. Implement large-scale biome climate fields and biome region placement.
3. Implement 1.18-inspired terrain density/noise for mountains, valleys, lowlands, and coastlines.
4. Implement 3D cave carving and underground chambers.
5. Integrate 1.12.2-compatible surface rules, ores, lakes, and structures.
6. Test chunk borders, spawn areas, performance, and multiplayer compatibility.

## Installation (when a release is available)

Install the matching Forge 1.12.2 build on the server and every client that joins, then select the ModernWorldGeneration world type when creating a new world. Do not install this unfinished repository as a playable mod yet.
