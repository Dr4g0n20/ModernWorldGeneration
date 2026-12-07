package com.topeagleservers.modernworldgeneration.world.terrain;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.feature.WorldGenMinable;

import java.util.Random;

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

    private static final Gson GSON = new Gson();

    private final TerrainDensity terrainDensity;
    private final long terrainSeed;
    private final World world;

    public ModernChunkGenerator(World world, long seed, boolean mapFeaturesEnabled, String generatorOptions) {
        super(world, seed, mapFeaturesEnabled, increaseStructureFrequency(generatorOptions));
        this.terrainDensity = new TerrainDensity(seed);
        this.terrainSeed = seed;
        this.world = world;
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

        carveLargerCaves(chunk, chunkX, chunkZ);
        addVolumetricOverhangs(chunk, chunkX, chunkZ, heights);
        addFloatingIslands(chunk, chunkX, chunkZ);
        addCaveOres(chunk, chunkX, chunkZ);

        chunk.generateSkylightMap();
        return chunk;
    }

    /**
     * Makes configurable vanilla Overworld structures more frequent while
     * retaining other generator options supplied by the world.
     */
    private static String increaseStructureFrequency(String generatorOptions) {
        JsonObject options;
        if (generatorOptions == null || generatorOptions.trim().isEmpty()) {
            options = new JsonObject();
        } else {
            try {
                options = new JsonParser().parse(generatorOptions).getAsJsonObject();
            } catch (RuntimeException exception) {
                options = new JsonObject();
            }
        }

        // Reduced spacing increases village, monument and mansion attempts.
        options.addProperty("villageDistance", 22);
        options.addProperty("villageSeparation", 5);
        options.addProperty("oceanMonumentDistance", 22);
        options.addProperty("oceanMonumentSeparation", 3);
        options.addProperty("woodlandMansionDistance", 54);
        options.addProperty("woodlandMansionSeparation", 13);
        options.addProperty("strongholdCount", 384);
        options.addProperty("mineshaftChance", 0.03);
        return GSON.toJson(options);
    }

    /**
     * Adds larger, deterministic cave tunnels and chambers. Each source chunk
     * contributes to a 3x3 neighborhood, and carving is clipped to the chunk
     * currently being generated so tunnel paths remain consistent at borders.
     */
    private void carveLargerCaves(Chunk chunk, int chunkX, int chunkZ) {
        for (int sourceZ = chunkZ - 1; sourceZ <= chunkZ + 1; sourceZ++) {
            for (int sourceX = chunkX - 1; sourceX <= chunkX + 1; sourceX++) {
                long caveSeed = mix(terrainSeed
                    ^ ((long) sourceX * 341873128712L)
                    ^ ((long) sourceZ * 132897987541L)
                    ^ 0x6A09E667F3BCC909L);
                Random random = new Random(caveSeed);
                int systems = 3 + random.nextInt(2);

                for (int system = 0; system < systems; system++) {
                    double x = sourceX * 16 + random.nextInt(16);
                    double y = 8 + random.nextInt(241);
                    double z = sourceZ * 16 + random.nextInt(16);
                    double yaw = random.nextDouble() * Math.PI * 2.0;
                    double pitch = (random.nextDouble() - 0.5) * 0.35;
                    int length = 75 + random.nextInt(66);
                    double radius = 5.0 + random.nextDouble() * 3.5;

                    for (int step = 0; step < length; step++) {
                        yaw += (random.nextDouble() - 0.5) * 0.28;
                        pitch = pitch * 0.7 + (random.nextDouble() - 0.5) * 0.12;
                        pitch = Math.max(-0.32, Math.min(0.32, pitch));
                        x += Math.cos(yaw) * 1.35;
                        z += Math.sin(yaw) * 1.35;
                        y = Math.max(6.0, Math.min(250.0, y + pitch * 1.7));

                        double chamber = step % 13 == 0 && random.nextInt(3) == 0
                            ? 2.0 + random.nextDouble() * 1.3 : 1.0;
                        double radiusX = radius * chamber;
                        double radiusY = radius * (0.75 + random.nextDouble() * 0.35) * chamber;
                        double radiusZ = radius * chamber;
                        carveCaveSphere(chunk, chunkX, chunkZ, x, y, z, radiusX, radiusY, radiusZ);
                    }

                    // Large chambers branch off the main tunnels. Some low
                    // chambers become underground lakes with occasional falls.
                    if (system == 0 && random.nextInt(3) == 0) {
                        double roomX = x;
                        double roomY = 12 + random.nextInt(54);
                        double roomZ = z;
                        double roomRadiusX = 11.0 + random.nextDouble() * 9.0;
                        double roomRadiusY = 6.0 + random.nextDouble() * 5.0;
                        double roomRadiusZ = 11.0 + random.nextDouble() * 9.0;
                        carveCaveSphere(chunk, chunkX, chunkZ, roomX, roomY, roomZ,
                            roomRadiusX, roomRadiusY, roomRadiusZ);

                        if (roomY < 55 && random.nextInt(3) != 0) {
                            int lakeFloor = Math.max(7, (int) Math.floor(roomY - roomRadiusY * 0.72));
                            int waterLine = Math.max(lakeFloor + 1,
                                (int) Math.floor(roomY - roomRadiusY * 0.25));
                            fillUndergroundLake(chunk, chunkX, chunkZ, roomX, roomZ,
                                roomRadiusX * 0.72, roomRadiusZ * 0.72, lakeFloor, waterLine);

                            if (random.nextInt(4) == 0) {
                                double fallX = roomX + roomRadiusX * 0.32;
                                double fallZ = roomZ;
                                int fallTop = (int) Math.floor(roomY + roomRadiusY * 0.55);
                                for (int fallY = waterLine + 1; fallY <= fallTop; fallY++) {
                                    carveCaveSphere(chunk, chunkX, chunkZ, fallX, fallY, fallZ,
                                        1.15, 1.15, 1.15);
                                    BlockPos waterPos = new BlockPos((int) Math.floor(fallX),
                                        fallY, (int) Math.floor(fallZ));
                                    if (chunk.getBlockState(waterPos).getBlock() == Blocks.AIR) {
                                        chunk.setBlockState(waterPos, Blocks.WATER.getDefaultState());
                                    }
                                }
                            }
                        }
                    }

                    // A deterministic subset of cave systems gets a winding
                    // shaft that reaches the local surface. It carves only
                    // natural stone/dirt/gravel, preserving structure blocks.
                    if (system == 0 && random.nextInt(5) == 0) {
                        double shaftX = sourceX * 16 + random.nextInt(16);
                        double shaftZ = sourceZ * 16 + random.nextInt(16);
                        int surfaceY = terrainDensity.getSurfaceHeight((int) shaftX, (int) shaftZ);
                        double shaftY = 24 + random.nextInt(45);
                        double driftX = (random.nextDouble() - 0.5) * 0.35;
                        double driftZ = (random.nextDouble() - 0.5) * 0.35;
                        while (shaftY < surfaceY - 1) {
                            carveCaveSphere(chunk, chunkX, chunkZ, shaftX, shaftY, shaftZ,
                                2.5, 2.8, 2.5);
                            shaftX += driftX;
                            shaftZ += driftZ;
                            shaftY += 1.8;
                        }
                        carveCaveSphere(chunk, chunkX, chunkZ, shaftX, surfaceY, shaftZ,
                            3.0, 3.0, 3.0);
                    }
                }
            }
        }
    }

    private void fillUndergroundLake(Chunk chunk, int chunkX, int chunkZ,
                                      double centerX, double centerZ,
                                      double radiusX, double radiusZ,
                                      int floorY, int waterLine) {
        int minX = Math.max(chunkX << 4, (int) Math.floor(centerX - radiusX));
        int maxX = Math.min((chunkX << 4) + 15, (int) Math.ceil(centerX + radiusX));
        int minZ = Math.max(chunkZ << 4, (int) Math.floor(centerZ - radiusZ));
        int maxZ = Math.min((chunkZ << 4) + 15, (int) Math.ceil(centerZ + radiusZ));
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                double dx = (x + 0.5 - centerX) / radiusX;
                double dz = (z + 0.5 - centerZ) / radiusZ;
                if (dx * dx + dz * dz > 0.82) {
                    continue;
                }
                for (int y = floorY; y <= waterLine; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (chunk.getBlockState(pos).getBlock() == Blocks.AIR) {
                        chunk.setBlockState(pos, Blocks.WATER.getDefaultState());
                    }
                }
            }
        }
    }

    private void carveCaveSphere(Chunk chunk, int chunkX, int chunkZ,
                                 double centerX, double centerY, double centerZ,
                                 double radiusX, double radiusY, double radiusZ) {
        int minX = Math.max(chunkX << 4, (int) Math.floor(centerX - radiusX));
        int maxX = Math.min((chunkX << 4) + 15, (int) Math.ceil(centerX + radiusX));
        int minZ = Math.max(chunkZ << 4, (int) Math.floor(centerZ - radiusZ));
        int maxZ = Math.min((chunkZ << 4) + 15, (int) Math.ceil(centerZ + radiusZ));
        int minY = Math.max(6, (int) Math.floor(centerY - radiusY));
        int maxY = Math.min(252, (int) Math.ceil(centerY + radiusY));

        for (int worldZ = minZ; worldZ <= maxZ; worldZ++) {
            for (int worldX = minX; worldX <= maxX; worldX++) {
                double dx = (worldX + 0.5 - centerX) / radiusX;
                double dz = (worldZ + 0.5 - centerZ) / radiusZ;
                for (int y = minY; y <= maxY; y++) {
                    double dy = (y + 0.5 - centerY) / radiusY;
                    if (dx * dx + dy * dy + dz * dz > 1.0) {
                        continue;
                    }

                    BlockPos pos = new BlockPos(worldX, y, worldZ);
                    net.minecraft.block.state.IBlockState state = chunk.getBlockState(pos);
                    if (isCaveCarvable(state.getBlock())) {
                        chunk.setBlockState(pos, Blocks.AIR.getDefaultState());
                    }
                }
            }
        }
    }

    private boolean isCaveCarvable(net.minecraft.block.Block block) {
        // Stone variants share Blocks.STONE in 1.12.2. Keep the whitelist
        // narrow so tunnels avoid wood, bricks, and most structure materials.
        return block == Blocks.STONE
            || block == Blocks.DIRT
            || block == Blocks.GRASS
            || block == Blocks.GRAVEL
            || block == Blocks.COAL_ORE
            || block == Blocks.IRON_ORE
            || block == Blocks.GOLD_ORE
            || block == Blocks.REDSTONE_ORE
            || block == Blocks.DIAMOND_ORE
            || block == Blocks.LAPIS_ORE
            || block == Blocks.EMERALD_ORE
            || block == Blocks.QUARTZ_ORE;
    }

    /**
     * Places additional ore veins directly into exposed cave walls after all
     * custom cave carving is complete. Only stone touching cave air is used,
     * so this pass enriches caves rather than increasing surface ore exposure.
     */
    private void addCaveOres(Chunk chunk, int chunkX, int chunkZ) {
        if (world.provider.getDimension() != 0) {
            return;
        }

        Random random = new Random(mix(terrainSeed
            ^ ((long) chunkX * 341873128712L)
            ^ ((long) chunkZ * 132897987541L)
            ^ 0x2F6E2B1D4C3A5967L));

        // Strongly enrich cave walls with exposed ore clusters. Common ores
        // are abundant; iron-tier-and-better ores are also noticeably easier
        // to find, while emerald remains the rarest.
        addCaveOreVeins(chunk, Blocks.COAL_ORE, 48, 5, 10, 8, 128, random);
        addCaveOreVeins(chunk, Blocks.IRON_ORE, 36, 5, 9, 8, 64, random);
        addCaveOreVeins(chunk, Blocks.GOLD_ORE, 20, 4, 8, 5, 32, random);
        addCaveOreVeins(chunk, Blocks.REDSTONE_ORE, 18, 4, 8, 5, 16, random);
        addCaveOreVeins(chunk, Blocks.LAPIS_ORE, 12, 4, 8, 5, 32, random);
        addCaveOreVeins(chunk, Blocks.DIAMOND_ORE, 12, 3, 7, 5, 16, random);
        addCaveOreVeins(chunk, Blocks.EMERALD_ORE, 4, 2, 5, 4, 32, random);
    }

    private void addCaveOreVeins(Chunk chunk, net.minecraft.block.Block ore,
                                 int attempts, int minVeinSize, int maxVeinSize,
                                 int minY, int maxY, Random random) {
        for (int attempt = 0; attempt < attempts; attempt++) {
            BlockPos start = null;

            // Find a stone block that is visibly part of a cave wall.
            for (int search = 0; search < 80 && start == null; search++) {
                int x = 1 + random.nextInt(14);
                int y = minY + random.nextInt(maxY - minY + 1);
                int z = 1 + random.nextInt(14);
                BlockPos candidate = new BlockPos((chunk.x << 4) + x, y, (chunk.z << 4) + z);
                if (isCaveWallStone(chunk, candidate)) {
                    start = candidate;
                }
            }

            if (start == null) {
                continue;
            }

            int veinSize = minVeinSize + random.nextInt(maxVeinSize - minVeinSize + 1);
            BlockPos cursor = start;
            for (int placed = 0; placed < veinSize; placed++) {
                // Small random walks create irregular, exposed clusters.
                BlockPos candidate = cursor.add(
                    random.nextInt(3) - 1,
                    random.nextInt(3) - 1,
                    random.nextInt(3) - 1
                );
                if (candidate.getY() >= minY && candidate.getY() <= maxY
                    && candidate.getX() > (chunk.x << 4)
                    && candidate.getX() < (chunk.x << 4) + 15
                    && candidate.getZ() > (chunk.z << 4)
                    && candidate.getZ() < (chunk.z << 4) + 15
                    && isCaveWallStone(chunk, candidate)) {
                    chunk.setBlockState(candidate, ore.getDefaultState());
                    cursor = candidate;
                } else if (isCaveWallStone(chunk, cursor)) {
                    chunk.setBlockState(cursor, ore.getDefaultState());
                }
            }
        }
    }

    private boolean isCaveWallStone(Chunk chunk, BlockPos pos) {
        if (chunk.getBlockState(pos).getBlock() != Blocks.STONE) {
            return false;
        }

        return chunk.getBlockState(pos.up()).getBlock() == Blocks.AIR
            || chunk.getBlockState(pos.down()).getBlock() == Blocks.AIR
            || chunk.getBlockState(pos.north()).getBlock() == Blocks.AIR
            || chunk.getBlockState(pos.south()).getBlock() == Blocks.AIR
            || chunk.getBlockState(pos.east()).getBlock() == Blocks.AIR
            || chunk.getBlockState(pos.west()).getBlock() == Blocks.AIR;
    }

    /**
     * Adds a modest second pass of vanilla ore veins after normal population.
     * This increases ore frequency without replacing the original 1.12.2 ores.
     */
    @Override
    public void populate(int chunkX, int chunkZ) {
        super.populate(chunkX, chunkZ);
        if (world.provider.getDimension() != 0) {
            return;
        }

        Random random = new Random(mix(terrainSeed
            ^ ((long) chunkX * 341873128712L)
            ^ ((long) chunkZ * 132897987541L)
            ^ 0x510E527FADE682D1L));

        addExtraOre(Blocks.COAL_ORE, 17, 26, 0, 128, random, chunkX, chunkZ);
        addExtraOre(Blocks.IRON_ORE, 9, 16, 0, 64, random, chunkX, chunkZ);
        // These ores require an iron pickaxe (or better). Increase the
        // extra-pass attempts fourfold while preserving vanilla vein sizes.
        addExtraOre(Blocks.GOLD_ORE, 9, 96, 0, 32, random, chunkX, chunkZ);
        addExtraOre(Blocks.REDSTONE_ORE, 8, 56, 0, 16, random, chunkX, chunkZ);
        addExtraOre(Blocks.DIAMOND_ORE, 8, 48, 0, 16, random, chunkX, chunkZ);
        addExtraOre(Blocks.LAPIS_ORE, 7, 4, 0, 32, random, chunkX, chunkZ);
        addExtraOre(Blocks.EMERALD_ORE, 1, 16, 4, 32, random, chunkX, chunkZ);
    }

    private void addExtraOre(net.minecraft.block.Block ore, int veinSize, int attempts,
                             int minY, int maxY, Random random, int chunkX, int chunkZ) {
        WorldGenMinable generator = new WorldGenMinable(ore.getDefaultState(), veinSize);
        for (int attempt = 0; attempt < attempts; attempt++) {
            int x = (chunkX << 4) + random.nextInt(16);
            int y = minY + random.nextInt(maxY - minY + 1);
            int z = (chunkZ << 4) + random.nextInt(16);
            generator.generate(world, random, new BlockPos(x, y, z));
        }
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
