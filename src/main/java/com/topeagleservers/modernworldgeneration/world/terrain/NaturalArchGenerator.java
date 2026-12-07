package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;

import java.util.Random;

/**
 * Creates deterministic natural stone arches from existing Overworld stone.
 * Each arch is generated from a world-grid cell so adjoining chunks build the
 * same continuous formation without requiring a structure template.
 */
public class NaturalArchGenerator {
    private static final int GRID_SIZE = 192;
    private static final double TUBE_RADIUS = 3.4;

    private final long seed;
    private final TerrainDensity terrainDensity;

    public NaturalArchGenerator(long seed, TerrainDensity terrainDensity) {
        this.seed = seed;
        this.terrainDensity = terrainDensity;
    }

    public void generate(Chunk chunk, int chunkX, int chunkZ) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int firstCellX = Math.floorDiv(startX - 64, GRID_SIZE);
        int lastCellX = Math.floorDiv(startX + 15 + 64, GRID_SIZE);
        int firstCellZ = Math.floorDiv(startZ - 64, GRID_SIZE);
        int lastCellZ = Math.floorDiv(startZ + 15 + 64, GRID_SIZE);

        for (int cellZ = firstCellZ; cellZ <= lastCellZ; cellZ++) {
            for (int cellX = firstCellX; cellX <= lastCellX; cellX++) {
                long archSeed = mix(seed ^ ((long) cellX * 341873128712L)
                    ^ ((long) cellZ * 132897987541L) ^ 0x4D595DF4D0F33173L);
                if (Math.floorMod(archSeed, 100) >= 42) {
                    continue;
                }

                Random random = new Random(archSeed);
                boolean alongX = random.nextBoolean();
                int centerX = cellX * GRID_SIZE + 96 + random.nextInt(49) - 24;
                int centerZ = cellZ * GRID_SIZE + 96 + random.nextInt(49) - 24;
                int span = 36 + random.nextInt(19);
                double halfSpan = span / 2.0;
                int startWorldX = centerX + (alongX ? (int) -halfSpan : 0);
                int startWorldZ = centerZ + (alongX ? 0 : (int) -halfSpan);
                int endWorldX = centerX + (alongX ? (int) halfSpan : 0);
                int endWorldZ = centerZ + (alongX ? 0 : (int) halfSpan);

                if (endWorldX + 5 < startX || startWorldX - 5 > startX + 15
                    || endWorldZ + 5 < startZ || startWorldZ - 5 > startZ + 15) {
                    continue;
                }

                int startHeight = terrainDensity.getSurfaceHeight(startWorldX, startWorldZ);
                int endHeight = terrainDensity.getSurfaceHeight(endWorldX, endWorldZ);
                if (startHeight < 64 || endHeight < 64 || Math.abs(startHeight - endHeight) > 22
                    || startHeight > 185 || endHeight > 185) {
                    continue;
                }

                int highestGround = Math.max(startHeight, endHeight);
                for (int sample = 1; sample < 6; sample++) {
                    double t = sample / 6.0;
                    int sx = (int) Math.round(startWorldX + (endWorldX - startWorldX) * t);
                    int sz = (int) Math.round(startWorldZ + (endWorldZ - startWorldZ) * t);
                    highestGround = Math.max(highestGround, terrainDensity.getSurfaceHeight(sx, sz));
                }

                // The arch rises above the terrain between its two anchor points.
                int rise = 19 + random.nextInt(13);
                int apexY = Math.min(238, highestGround + rise);
                int steps = span * 2;
                for (int step = 0; step <= steps; step++) {
                    double t = step / (double) steps;
                    double x = startWorldX + (endWorldX - startWorldX) * t;
                    double z = startWorldZ + (endWorldZ - startWorldZ) * t;
                    double baseY = startHeight + (endHeight - startHeight) * t;
                    double y = baseY + (apexY - (startHeight + endHeight) / 2.0) * Math.sin(Math.PI * t);
                    placeTubeSection(chunk, chunkX, chunkZ, x, y, z);
                }
            }
        }
    }

    private void placeTubeSection(Chunk chunk, int chunkX, int chunkZ,
                                  double centerX, double centerY, double centerZ) {
        int minX = Math.max(chunkX << 4, (int) Math.floor(centerX - TUBE_RADIUS));
        int maxX = Math.min((chunkX << 4) + 15, (int) Math.ceil(centerX + TUBE_RADIUS));
        int minZ = Math.max(chunkZ << 4, (int) Math.floor(centerZ - TUBE_RADIUS));
        int maxZ = Math.min((chunkZ << 4) + 15, (int) Math.ceil(centerZ + TUBE_RADIUS));
        int minY = Math.max(6, (int) Math.floor(centerY - TUBE_RADIUS));
        int maxY = Math.min(250, (int) Math.ceil(centerY + TUBE_RADIUS));

        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    double dx = x + 0.5 - centerX;
                    double dy = y + 0.5 - centerY;
                    double dz = z + 0.5 - centerZ;
                    if (dx * dx + dy * dy + dz * dz > TUBE_RADIUS * TUBE_RADIUS) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(x, y, z);
                    if (chunk.getBlockState(pos).getBlock() == Blocks.AIR) {
                        chunk.setBlockState(pos, Blocks.STONE.getDefaultState());
                    }
                }
            }
        }
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
