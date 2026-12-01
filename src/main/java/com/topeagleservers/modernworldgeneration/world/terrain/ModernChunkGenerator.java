package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorOverworld;

/**
 * Applies a 3D density field to vanilla-generated 1.12.2 terrain.
 *
 * Vanilla still supplies the base blocks, caves, ores and surface materials.
 * The density field determines the new surface profile, and each column is
 * shifted to that profile while preserving the existing world-height limits.
 */
public class ModernChunkGenerator extends ChunkGeneratorOverworld {
    private final TerrainDensity terrainDensity;

    public ModernChunkGenerator(World world, long seed, boolean mapFeaturesEnabled, String generatorOptions) {
        super(world, seed, mapFeaturesEnabled, generatorOptions);
        this.terrainDensity = new TerrainDensity(seed);
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        Chunk chunk = super.generateChunk(chunkX, chunkZ);

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int worldX = (chunkX << 4) + localX;
                int worldZ = (chunkZ << 4) + localZ;

                // Keep fully submerged terrain unchanged for now; river and
                // ocean-floor shaping will be handled by a later pass.
                int currentHeight = Math.min(255, chunk.getHeightValue(localX, localZ));
                if (currentHeight <= 64) {
                    continue;
                }

                int targetHeight = terrainDensity.getSurfaceHeight(worldX, worldZ);
                int offset = targetHeight - currentHeight;

                if (offset != 0) {
                    shiftColumn(chunk, worldX, worldZ, offset, currentHeight);
                }
            }
        }

        chunk.generateSkylightMap();
        return chunk;
    }

    /**
     * Moves the generated column while leaving the bottom six layers untouched.
     * A positive offset raises the terrain; a negative offset lowers it.
     */
    private void shiftColumn(Chunk chunk, int worldX, int worldZ, int offset, int topY) {
        final int minY = 6;
        final int maxY = 255;

        if (offset > 0 && offset > maxY - topY) {
            offset = maxY - topY;
        }
        if (offset < 0 && offset < minY - topY) {
            offset = minY - topY;
        }

        int clearToY = Math.max(topY, topY + offset);
        net.minecraft.block.state.IBlockState[] original =
            new net.minecraft.block.state.IBlockState[topY - minY + 1];

        for (int y = minY; y <= topY; y++) {
            original[y - minY] = chunk.getBlockState(new BlockPos(worldX, y, worldZ));
        }

        for (int y = minY; y <= clearToY; y++) {
            chunk.setBlockState(new BlockPos(worldX, y, worldZ), Blocks.AIR.getDefaultState());
        }

        for (int y = minY; y <= topY; y++) {
            int targetY = y + offset;
            if (targetY >= minY && targetY <= maxY) {
                chunk.setBlockState(new BlockPos(worldX, targetY, worldZ), original[y - minY]);
            }
        }

        // Keep the base of raised columns solid rather than leaving an artificial void.
        if (offset > 0) {
            for (int y = minY; y < minY + offset; y++) {
                chunk.setBlockState(new BlockPos(worldX, y, worldZ), Blocks.STONE.getDefaultState());
            }
        }
    }
}
