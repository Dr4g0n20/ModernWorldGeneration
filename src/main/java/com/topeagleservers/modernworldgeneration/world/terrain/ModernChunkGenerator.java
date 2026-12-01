package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorOverworld;

/**
 * Applies rugged terrain, rocky overhang shelves and floating islands to
 * vanilla-generated 1.12.2 terrain.
 *
 * Vanilla still supplies the base blocks, caves, ores and surface materials.
 * The density field controls the mountain profile; additional deterministic
 * 3D features create overhangs and disconnected floating landforms.
 */
public class ModernChunkGenerator extends ChunkGeneratorOverworld {
    private static final int OVERHANG_RADIUS = 6;
    private static final int VOLUMETRIC_RADIUS = 10;
    private static final int ISLAND_GRID_SIZE = 112;

    private final TerrainDensity terrainDensity;
    private final long terrainSeed;

    public ModernChunkGenerator(World world, long seed, boolean mapFeaturesEnabled, String generatorOptions) {
        super(world, seed, mapFeaturesEnabled, generatorOptions);
        this.terrainDensity = new TerrainDensity(seed);
        this.terrainSeed = seed;
    }

    @Override
    public Chunk generateChunk(int chunkX, int chunkZ) {
        Chunk chunk = super.generateChunk(chunkX, chunkZ);
        int[][] heights = new int[16][16];

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int worldX = (chunkX << 4) + localX;
                int worldZ = (chunkZ << 4) + localZ;

                // Keep fully submerged terrain unchanged for now; river and
                // ocean-floor shaping will be handled by a later pass.
                int currentHeight = Math.min(255, chunk.getHeightValue(localX, localZ));
                if (currentHeight > 64) {
                    int targetHeight = terrainDensity.getSurfaceHeight(worldX, worldZ);
                    int offset = targetHeight - currentHeight;

                    if (offset != 0) {
                        shiftColumn(chunk, worldX, worldZ, offset, currentHeight);
                    }
                    heights[localX][localZ] = targetHeight;
                } else {
                    heights[localX][localZ] = currentHeight;
                }
            }
        }

        addVolumetricOverhangs(chunk, chunkX, chunkZ, heights);
        addFloatingIslands(chunk, chunkX, chunkZ);

        chunk.generateSkylightMap();
        return chunk;
    }

    /**
     * Adds broad rock shelves beneath nearby high peaks. These extend out from
     * steep mountain faces, creating ledges and overhanging cliff profiles
     * instead of relying entirely on vertical column shapes.
     */
    private void addOverhangShelves(Chunk chunk, int chunkX, int chunkZ, int[][] heights) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int border = OVERHANG_RADIUS;
        int[][] surrounding = new int[16 + border * 2][16 + border * 2];

        // Sample a border around the chunk so the feature remains continuous
        // when it crosses a chunk boundary.
        for (int z = 0; z < surrounding.length; z++) {
            for (int x = 0; x < surrounding[z].length; x++) {
                surrounding[x][z] = terrainDensity.getSurfaceHeight(
                    startX + x - border,
                    startZ + z - border
                );
            }
        }

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int baseHeight = heights[localX][localZ];
                if (baseHeight <= 64) {
                    continue;
                }

                int nearbyPeak = baseHeight;
                for (int dz = -border; dz <= border; dz++) {
                    for (int dx = -border; dx <= border; dx++) {
                        nearbyPeak = Math.max(
                            nearbyPeak,
                            surrounding[localX + border + dx][localZ + border + dz]
                        );
                    }
                }

                int heightDifference = nearbyPeak - baseHeight;
                if (heightDifference < 18 || heightDifference > 58) {
                    continue;
                }

                int shelfTop = nearbyPeak - 7;
                if (shelfTop <= baseHeight + 2 || shelfTop > 250) {
                    continue;
                }

                int worldX = startX + localX;
                int worldZ = startZ + localZ;
                double roughness = hashNoise(worldX >> 2, shelfTop >> 2, worldZ >> 2, 0x71A5B39DL);
                if (roughness < -0.18) {
                    continue;
                }

                int thickness = 2 + (int) (Math.abs(roughness) * 4.0);
                for (int y = shelfTop - thickness; y <= shelfTop; y++) {
                    BlockPos pos = new BlockPos(worldX, y, worldZ);
                    if (chunk.getBlockState(pos).getBlock() == Blocks.AIR) {
                        chunk.setBlockState(pos, Blocks.STONE.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Builds irregular 3D rock masses along steep mountain faces. Unlike the
     * old flat shelves, this pass samples a continuous density field in X/Y/Z,
     * leaving pockets and tunnels through some of the overhanging formations.
     */
    private void addVolumetricOverhangs(Chunk chunk, int chunkX, int chunkZ, int[][] heights) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int border = VOLUMETRIC_RADIUS;
        int width = 16 + border * 2;
        int[][] surrounding = new int[width][width];

        // Include a border so the same density field continues across chunks.
        for (int z = 0; z < width; z++) {
            for (int x = 0; x < width; x++) {
                surrounding[x][z] = terrainDensity.getSurfaceHeight(
                    startX + x - border, startZ + z - border
                );
            }
        }

        for (int localZ = 0; localZ < 16; localZ++) {
            for (int localX = 0; localX < 16; localX++) {
                int baseHeight = heights[localX][localZ];
                if (baseHeight <= 64) {
                    continue;
                }

                int nearbyPeak = baseHeight;
                for (int dz = -border; dz <= border; dz++) {
                    for (int dx = -border; dx <= border; dx++) {
                        if (dx * dx + dz * dz > border * border) {
                            continue;
                        }
                        nearbyPeak = Math.max(nearbyPeak,
                            surrounding[localX + border + dx][localZ + border + dz]);
                    }
                }

                int relief = nearbyPeak - baseHeight;
                if (relief < 20 || relief > 78) {
                    continue;
                }

                int worldX = startX + localX;
                int worldZ = startZ + localZ;
                double ledgeVariation = noise3D(
                    worldX * 0.045, nearbyPeak * 0.035, worldZ * 0.045,
                    0x71A5B39DL
                );
                int ledgeTop = nearbyPeak - 6 + (int) Math.round(ledgeVariation * 3.0);
                int verticalRadius = 5 + Math.min(6, relief / 10);
                int minY = Math.max(baseHeight + 2, ledgeTop - verticalRadius);
                int maxY = Math.min(250, ledgeTop + 2);

                for (int y = minY; y <= maxY; y++) {
                    double vertical = 1.0 - Math.abs(
                        (y - (ledgeTop - 1)) / (double) (verticalRadius + 2)
                    );
                    double broadNoise = noise3D(
                        worldX * 0.055, y * 0.075, worldZ * 0.055, 0x2C1B3C6DL
                    );
                    double detailNoise = noise3D(
                        worldX * 0.14, y * 0.18, worldZ * 0.14, 0x6D2B79F5L
                    );
                    double density = vertical + broadNoise * 0.48 + detailNoise * 0.20 - 0.48;
                    if (density <= 0.0) {
                        continue;
                    }

                    // Carve irregular voids through the added rock. Since this
                    // only affects newly placed blocks, vanilla caves and ores
                    // in the original terrain remain untouched.
                    double cavity = noise3D(
                        worldX * 0.085, y * 0.11, worldZ * 0.085, 0x4A71C3D9L
                    );
                    if (cavity > 0.52 && y < ledgeTop) {
                        continue;
                    }

                    BlockPos pos = new BlockPos(worldX, y, worldZ);
                    if (chunk.getBlockState(pos).getBlock() == Blocks.AIR) {
                        chunk.setBlockState(pos, Blocks.STONE.getDefaultState());
                    }
                }
            }
        }
    }

    /**
     * Smooth deterministic 3D value noise used by the volumetric rock pass.
     */
    private double noise3D(double x, double y, double z, long salt) {
        int x0 = floor(x);
        int y0 = floor(y);
        int z0 = floor(z);
        double tx = fade(x - x0);
        double ty = fade(y - y0);
        double tz = fade(z - z0);

        double x00 = lerp(hashNoise(x0, y0, z0, salt),
            hashNoise(x0 + 1, y0, z0, salt), tx);
        double x10 = lerp(hashNoise(x0, y0 + 1, z0, salt),
            hashNoise(x0 + 1, y0 + 1, z0, salt), tx);
        double x01 = lerp(hashNoise(x0, y0, z0 + 1, salt),
            hashNoise(x0 + 1, y0, z0 + 1, salt), tx);
        double x11 = lerp(hashNoise(x0, y0 + 1, z0 + 1, salt),
            hashNoise(x0 + 1, y0 + 1, z0 + 1, salt), tx);
        return lerp(lerp(x00, x10, ty), lerp(x01, x11, ty), tz);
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

    /**
     * Generates sparse, irregular floating landmasses from deterministic
     * ellipsoidal 3D shapes. Candidate islands are based on a world grid, so
     * the same island is generated consistently across chunk boundaries.
     */
    private void addFloatingIslands(Chunk chunk, int chunkX, int chunkZ) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        int firstCellX = Math.floorDiv(startX - 57, ISLAND_GRID_SIZE);
        int lastCellX = Math.floorDiv(startX + 15 + 28, ISLAND_GRID_SIZE);
        int firstCellZ = Math.floorDiv(startZ - 57, ISLAND_GRID_SIZE);
        int lastCellZ = Math.floorDiv(startZ + 15 + 28, ISLAND_GRID_SIZE);

        for (int cellZ = firstCellZ; cellZ <= lastCellZ; cellZ++) {
            for (int cellX = firstCellX; cellX <= lastCellX; cellX++) {
                long islandSeed = mix(terrainSeed ^ ((long) cellX * 341873128712L)
                    ^ ((long) cellZ * 132897987541L) ^ 0x3C79AC492BA7B653L);

                if (positiveModulo(islandSeed, 100) >= 38) {
                    continue;
                }

                int centerX = cellX * ISLAND_GRID_SIZE + (int) positiveModulo(islandSeed >>> 7, 65) - 32;
                int centerZ = cellZ * ISLAND_GRID_SIZE + (int) positiveModulo(islandSeed >>> 15, 65) - 32;
                int radiusX = 12 + (int) positiveModulo(islandSeed >>> 23, 14);
                int radiusZ = 12 + (int) positiveModulo(islandSeed >>> 31, 14);
                int radiusY = 5 + (int) positiveModulo(islandSeed >>> 39, 7);
                int centerY = 145 + (int) positiveModulo(islandSeed >>> 47, 75);

                if (centerX + radiusX < startX || centerX - radiusX > startX + 15
                    || centerZ + radiusZ < startZ || centerZ - radiusZ > startZ + 15) {
                    continue;
                }

                // Keep islands visibly detached from the tallest terrain below.
                int groundHeight = terrainDensity.getSurfaceHeight(centerX, centerZ);
                if (centerY - radiusY < groundHeight + 22 || centerY + radiusY > 250) {
                    continue;
                }

                int minX = Math.max(startX, centerX - radiusX);
                int maxX = Math.min(startX + 15, centerX + radiusX);
                int minZ = Math.max(startZ, centerZ - radiusZ);
                int maxZ = Math.min(startZ + 15, centerZ + radiusZ);

                for (int worldZ = minZ; worldZ <= maxZ; worldZ++) {
                    for (int worldX = minX; worldX <= maxX; worldX++) {
                        double dx = (worldX - centerX) / (double) radiusX;
                        double dz = (worldZ - centerZ) / (double) radiusZ;
                        double horizontal = dx * dx + dz * dz;
                        if (horizontal >= 1.0) {
                            continue;
                        }

                        double verticalRadius = Math.sqrt(1.0 - horizontal) * radiusY;
                        int minY = Math.max(7, centerY - (int) Math.ceil(verticalRadius));
                        int maxY = Math.min(250, centerY + (int) Math.ceil(verticalRadius));

                        for (int y = minY; y <= maxY; y++) {
                            double dy = (y - centerY) / (double) radiusY;
                            double shape = horizontal + dy * dy;
                            double roughness = hashNoise(worldX >> 2, y >> 2, worldZ >> 2, islandSeed);
                            if (shape > 1.0 + roughness * 0.13) {
                                continue;
                            }

                            BlockPos pos = new BlockPos(worldX, y, worldZ);
                            if (chunk.getBlockState(pos).getBlock() != Blocks.AIR) {
                                continue;
                            }

                            // Grass on exposed upper faces; stone forms the
                            // body and underside of each floating landmass.
                            boolean exposedTop = chunk.getBlockState(pos.up()).getBlock() == Blocks.AIR;
                            if (exposedTop && dy > 0.35) {
                                chunk.setBlockState(pos, Blocks.GRASS.getDefaultState());
                            } else if (dy > 0.0 && dy < 0.8 && y > centerY - 2) {
                                chunk.setBlockState(pos, Blocks.DIRT.getDefaultState());
                            } else {
                                chunk.setBlockState(pos, Blocks.STONE.getDefaultState());
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Moves the generated column while leaving the bottom six layers untouched.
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

        if (offset > 0) {
            for (int y = minY; y < minY + offset; y++) {
                chunk.setBlockState(new BlockPos(worldX, y, worldZ), Blocks.STONE.getDefaultState());
            }
        }
    }

    private double hashNoise(int x, int y, int z, long salt) {
        long value = mix(terrainSeed ^ salt ^ ((long) x * 341873128712L)
            ^ ((long) y * 132897987541L) ^ ((long) z * 42317861L));
        return ((value & 0xFFFFFFL) / 8388607.5) - 1.0;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static long positiveModulo(long value, int divisor) {
        return Math.floorMod(value, (long) divisor);
    }
}
