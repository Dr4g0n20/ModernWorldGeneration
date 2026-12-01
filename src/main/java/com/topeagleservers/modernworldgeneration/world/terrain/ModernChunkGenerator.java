package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorOverworld;

/**
 * Adds broad, smooth elevation changes to vanilla 1.12.2 terrain.
 *
 * This is an intentionally conservative first terrain pass: vanilla still
 * creates the caves, ores, surface materials and base terrain. We then move
 * each generated column as a unit, keeping the bedrock floor and world height.
 */
public class ModernChunkGenerator extends ChunkGeneratorOverworld {
    private final long terrainSeed;

    public ModernChunkGenerator(World world, long seed, boolean mapFeaturesEnabled, String generatorOptions) {
        super(world, seed, mapFeaturesEnabled, generatorOptions);
        this.terrainSeed = seed;
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        Chunk chunk = super.generateChunk(chunkX, chunkZ);

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int worldX = (chunkX << 4) + localX;
                int worldZ = (chunkZ << 4) + localZ;
                // Leave fully submerged columns alone so ocean surfaces remain level.
                int topY = Math.min(255, chunk.getHeightValue(localX, localZ));
                if (topY <= 64) {
                    continue;
                }

                int offset = elevationOffset(worldX, worldZ);

                if (offset != 0) {
                    shiftColumn(chunk, worldX, worldZ, offset, topY);
                }
            }
        }

        chunk.generateSkylightMap();
        return chunk;
    }

    /**
     * Creates rolling lowlands with occasional broad, ridged mountain belts.
     * The noise uses absolute world coordinates, so neighbouring chunks agree
     * on the same column elevations and do not develop chunk-edge seams.
     */
    private int elevationOffset(int x, int z) {
        double rolling = noise(x, z, 0.0018, 0.0018, 0x13579BDFL) * 5.0;
        double mountainField = noise(x, z, 0.00072, 0.00105, 0x2468ACE0L);
        double ridgeField = 1.0 - Math.abs(noise(x, z, 0.0024, 0.0024, 0x5A5A5A5AL));

        double mountainMask = clamp((mountainField + 0.15) / 0.75, 0.0, 1.0);
        mountainMask = mountainMask * mountainMask * (3.0 - 2.0 * mountainMask);
        double ridges = Math.pow(clamp((ridgeField - 0.48) / 0.52, 0.0, 1.0), 1.35);

        return (int) Math.round(rolling + mountainMask * ridges * 24.0);
    }

    /**
     * Moves the generated column while leaving the bottom six layers untouched.
     * A positive offset raises the terrain; a negative offset lowers it.
     */
    private void shiftColumn(Chunk chunk, int worldX, int worldZ, int offset, int topY) {
        final int minY = 6;
        final int maxY = 255;
        if (offset > 0 && offset > maxY - topY) offset = maxY - topY;
        if (offset < 0 && offset < minY - topY) offset = minY - topY;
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

    private double noise(double x, double z, double scaleX, double scaleZ, long salt) {
        double sampleX = x * scaleX;
        double sampleZ = z * scaleZ;
        int x0 = floor(sampleX);
        int z0 = floor(sampleZ);
        double tx = fade(sampleX - x0);
        double tz = fade(sampleZ - z0);

        double a = randomValue(x0, z0, salt);
        double b = randomValue(x0 + 1, z0, salt);
        double c = randomValue(x0, z0 + 1, salt);
        double d = randomValue(x0 + 1, z0 + 1, salt);
        double top = lerp(a, b, tx);
        double bottom = lerp(c, d, tx);
        return lerp(top, bottom, tz);
    }

    private double randomValue(int x, int z, long salt) {
        long value = terrainSeed ^ salt;
        value ^= (long) x * 341873128712L;
        value ^= (long) z * 132897987541L;
        value = (value ^ (value >>> 13)) * 1274126177L;
        value ^= value >>> 16;
        return ((value & 0xFFFFFFL) / 8388607.5) - 1.0;
    }

    private static int floor(double value) {
        int result = (int) value;
        return value < result ? result - 1 : result;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double amount) {
        return a + (b - a) * amount;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
