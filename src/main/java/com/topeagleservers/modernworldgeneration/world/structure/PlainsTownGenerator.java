package com.topeagleservers.modernworldgeneration.world.structure;

import com.topeagleservers.modernworldgeneration.world.ModernWorldType;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.init.Blocks;
import net.minecraft.util.Mirror;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.init.Biomes;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.structure.template.PlacementSettings;
import net.minecraft.world.gen.structure.template.Template;
import net.minecraftforge.fml.common.IWorldGenerator;

import java.util.Random;

/**
 * Generates a large plains settlement on naturally rugged terrain.
 *
 * The settlement is built from converted modern plains-village templates.
 * It is generated once from a deterministic anchor chunk; the surrounding
 * chunks are prepared first so the entire town is placed after their normal
 * population work has completed.
 */
public class PlainsTownGenerator implements IWorldGenerator {
    private static final int GRID_CHUNKS = 32;
    private static final int TOWN_RADIUS = 72;
    private static final int MIN_RELIEF = 12;
    private static final int MAX_RELIEF = 48;
    private static final ThreadLocal<Boolean> GENERATING_TOWN =
        new ThreadLocal<Boolean>();

    private static final String[] RESIDENTIAL_HOUSES = new String[] {
        "houses/plains_small_house_1",
        "houses/plains_small_house_2",
        "houses/plains_small_house_3",
        "houses/plains_small_house_4",
        "houses/plains_small_house_5",
        "houses/plains_small_house_6",
        "houses/plains_small_house_7",
        "houses/plains_small_house_8",
        "houses/plains_medium_house_1",
        "houses/plains_medium_house_2",
        "houses/plains_big_house_1"
    };

    private static final HousePlot[] HOUSE_PLOTS = new HousePlot[] {
        new HousePlot(-39, -25, Rotation.NONE),
        new HousePlot(-15, -40, Rotation.CLOCKWISE_90),
        new HousePlot(14, -40, Rotation.CLOCKWISE_180),
        new HousePlot(39, -22, Rotation.COUNTERCLOCKWISE_90),
        new HousePlot(40, 12, Rotation.NONE),
        new HousePlot(15, 39, Rotation.CLOCKWISE_90),
        new HousePlot(-16, 39, Rotation.CLOCKWISE_180),
        new HousePlot(-41, 12, Rotation.COUNTERCLOCKWISE_90)
    };

    private static final Building[] SPECIAL_BUILDINGS = new Building[] {
        new Building("houses/plains_library_1", -18, -12, Rotation.NONE),
        new Building("houses/plains_armorer_house_1", 12, -14, Rotation.CLOCKWISE_90),
        new Building("houses/plains_tool_smith_1", -12, 17, Rotation.CLOCKWISE_180),
        new Building("houses/plains_butcher_shop_1", 16, 17, Rotation.NONE),
        new Building("houses/plains_large_farm_1", -37, 43, Rotation.CLOCKWISE_90),
        new Building("houses/plains_animal_pen_3", 17, 43, Rotation.NONE),
        new Building("houses/plains_cartographer_house_1", 0, -58, Rotation.NONE),
        new Building("houses/plains_cleric_house_1", 41, -41, Rotation.CLOCKWISE_90),
        new Building("houses/plains_fisherman_house_1", 58, 0, Rotation.CLOCKWISE_180),
        new Building("houses/plains_fletcher_house_1", 41, 41, Rotation.COUNTERCLOCKWISE_90),
        new Building("houses/plains_shepherd_house_1", 0, 58, Rotation.NONE),
        new Building("houses/plains_weaponsmith_house_1", -41, 41, Rotation.CLOCKWISE_90),
        new Building("houses/plains_leatherworker_house_1", -58, 0, Rotation.CLOCKWISE_180),
        new Building("houses/plains_mason_house_1", -41, -41, Rotation.COUNTERCLOCKWISE_90)
    };

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.isRemote || world.provider.getDimension() != 0
            || world.getWorldType() != ModernWorldType.INSTANCE
            || Boolean.TRUE.equals(GENERATING_TOWN.get())) {
            return;
        }

        int cellX = Math.floorDiv(chunkX, GRID_CHUNKS);
        int cellZ = Math.floorDiv(chunkZ, GRID_CHUNKS);

        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                Candidate candidate = candidate(world.getSeed(), cellX + dx, cellZ + dz);
                if (candidate.chunkX == chunkX && candidate.chunkZ == chunkZ) {
                    generateTown(world, candidate);
                    return;
                }
            }
        }
    }

    private void generateTown(World world, Candidate candidate) {
        int centerX = (candidate.chunkX << 4) + 8;
        int centerZ = (candidate.chunkZ << 4) + 8;

        if (!isPlainsSite(world, centerX, centerZ)) {
            return;
        }

        if (!PlainsVillageTemplates.hasMinimumBuildings()) {
            return;
        }

        GENERATING_TOWN.set(Boolean.TRUE);
        try {
            // Prepare every chunk touched by the town. Nested world-generator
            // calls are suppressed by the thread-local guard above.
            int minChunkX = Math.floorDiv(centerX - TOWN_RADIUS, 16);
            int maxChunkX = Math.floorDiv(centerX + TOWN_RADIUS, 16);
            int minChunkZ = Math.floorDiv(centerZ - TOWN_RADIUS, 16);
            int maxChunkZ = Math.floorDiv(centerZ + TOWN_RADIUS, 16);

            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                for (int cx = minChunkX; cx <= maxChunkX; cx++) {
                    world.getChunkProvider().provideChunk(cx, cz);
                }
            }

            if (!hasSuitableFinishedTerrain(world, centerX, centerZ)) {
                return;
            }

            placeTown(world, centerX, centerZ, candidate.seed);
        } finally {
            GENERATING_TOWN.remove();
        }
    }

    private boolean isPlainsSite(World world, int centerX, int centerZ) {
        int[][] samples = {
            {0, 0}, {-40, -40}, {0, -40}, {40, -40},
            {-40, 0}, {40, 0}, {-40, 40}, {0, 40}, {40, 40}
        };
        for (int[] sample : samples) {
            if (world.getBiome(new BlockPos(centerX + sample[0], 64, centerZ + sample[1])) != Biomes.PLAINS) {
                return false;
            }
        }
        return true;
    }

    private boolean hasSuitableFinishedTerrain(World world, int centerX, int centerZ) {
        int[][] samples = {
            {0, 0}, {-44, -44}, {0, -44}, {44, -44},
            {-44, 0}, {44, 0}, {-44, 44}, {0, 44}, {44, 44}
        };

        int minimum = Integer.MAX_VALUE;
        int maximum = Integer.MIN_VALUE;
        int total = 0;
        for (int[] sample : samples) {
            int height = world.getHeight(new BlockPos(centerX + sample[0], 0, centerZ + sample[1])).getY();
            minimum = Math.min(minimum, height);
            maximum = Math.max(maximum, height);
            total += height;
        }

        int relief = maximum - minimum;
        int average = total / samples.length;
        return average >= 72 && average <= 170
            && relief >= MIN_RELIEF && relief <= MAX_RELIEF;
    }

    private void placeTown(World world, int centerX, int centerZ, long seed) {
        placePlaza(world, centerX, centerZ);

        Random houseRandom = new Random(seed ^ 0x41C64E6DL);
        java.util.List<String> remainingHouses =
            new java.util.ArrayList<String>(java.util.Arrays.asList(RESIDENTIAL_HOUSES));

        for (HousePlot plot : HOUSE_PLOTS) {
            String selectedHouse = chooseWeightedHouse(remainingHouses, houseRandom);
            if (selectedHouse == null) {
                continue;
            }
            Template template = PlainsVillageTemplates.get(selectedHouse);
            if (template == null) {
                continue;
            }
            placeBuilding(world, centerX, centerZ, template,
                plot.offsetX, plot.offsetZ, plot.rotation);
        }

        for (Building building : SPECIAL_BUILDINGS) {
            Template template = PlainsVillageTemplates.get(building.template);
            if (template != null) {
                placeBuilding(world, centerX, centerZ, template,
                    building.offsetX, building.offsetZ, building.rotation);
            }
        }

        placeCliffBridges(world, centerX, centerZ, seed);
        spawnVillagers(world, centerX, centerZ, seed);
    }

    /**
     * Selects each residential design at most once per town. The Weight value
     * is the template's actual non-air block count; a smaller count gives a
     * larger selection chance, so compact houses are naturally more common.
     */
    private String chooseWeightedHouse(java.util.List<String> available, Random random) {
        if (available.isEmpty()) {
            return null;
        }

        int totalWeight = 0;
        java.util.List<Integer> weights = new java.util.ArrayList<Integer>();
        for (String name : available) {
            Template template = PlainsVillageTemplates.get(name);
            int blockCount = template == null ? 0 : template.writeToNBT(new NBTTagCompound()).getTagList("blocks", 10).tagCount();
            int weight = blockCount <= 0 ? 1 : Math.max(1, 10000 / blockCount);
            weights.add(weight);
            totalWeight += weight;
        }

        int choice = random.nextInt(totalWeight);
        for (int i = 0; i < available.size(); i++) {
            choice -= weights.get(i);
            if (choice < 0) {
                return available.remove(i);
            }
        }
        return available.remove(available.size() - 1);
    }

    private void placeBuilding(World world, int centerX, int centerZ, Template template,
                               int offsetX, int offsetZ, Rotation rotation) {
        int x = centerX + offsetX;
        int z = centerZ + offsetZ;
        BlockPos origin = findBuildingOrigin(world, template, x, z);
        if (origin == null) {
            return;
        }

        prepareTerrace(world, template, origin);
        PlacementSettings settings = new PlacementSettings()
            .setRotation(rotation)
            .setMirror(Mirror.NONE)
            .setIgnoreEntities(true);
        template.addBlocksToWorld(world, origin, settings);
        connectPath(world, centerX, centerZ, x, z);
    }

    private BlockPos findBuildingOrigin(World world, Template template, int x, int z) {
        BlockPos size = template.getSize();
        int halfX = Math.max(1, size.getX() / 2);
        int halfZ = Math.max(1, size.getZ() / 2);
        int[] heights = {
            surface(world, x, z),
            surface(world, x - halfX, z - halfZ),
            surface(world, x + halfX, z - halfZ),
            surface(world, x - halfX, z + halfZ),
            surface(world, x + halfX, z + halfZ)
        };

        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int height : heights) {
            min = Math.min(min, height);
            max = Math.max(max, height);
        }
        if (max - min > 8) {
            return null;
        }

        // Median keeps a building on a local shelf instead of forcing it
        // to follow every small bump in the surrounding terrain.
        java.util.Arrays.sort(heights);
        return new BlockPos(x - halfX, heights[heights.length / 2], z - halfZ);
    }

    private int surface(World world, int x, int z) {
        return world.getHeight(new BlockPos(x, 0, z)).getY();
    }

    private void prepareTerrace(World world, Template template, BlockPos origin) {
        BlockPos size = template.getSize();
        int baseY = origin.getY();
        for (int x = 0; x < size.getX(); x++) {
            for (int z = 0; z < size.getZ(); z++) {
                int worldX = origin.getX() + x;
                int worldZ = origin.getZ() + z;
                int groundY = surface(world, worldX, worldZ);
                if (groundY < baseY - 1) {
                    for (int y = groundY - 1; y < baseY; y++) {
                        world.setBlockState(new BlockPos(worldX, y, worldZ),
                            Blocks.COBBLESTONE.getDefaultState(), 2);
                    }
                }
            }
        }
    }

    private void placePlaza(World world, int centerX, int centerZ) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                int y = surface(world, x, z) - 1;
                IBlockState state = Math.abs(dx) == 5 || Math.abs(dz) == 5
                    ? Blocks.GRASS_PATH.getDefaultState()
                    : Blocks.STONEBRICK.getDefaultState();
                world.setBlockState(new BlockPos(x, y, z), state, 2);
            }
        }

        int wellY = surface(world, centerX, centerZ) - 1;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (Math.abs(dx) == 1 || Math.abs(dz) == 1) {
                    world.setBlockState(new BlockPos(centerX + dx, wellY, centerZ + dz),
                        Blocks.STONE_BRICK_STAIRS.getDefaultState(), 2);
                }
            }
        }
        world.setBlockState(new BlockPos(centerX, wellY, centerZ), Blocks.STONEBRICK.getDefaultState(), 2);
        world.setBlockState(new BlockPos(centerX, wellY + 1, centerZ), Blocks.TORCH.getDefaultState(), 2);
    }

    private void connectPath(World world, int centerX, int centerZ, int targetX, int targetZ) {
        int steps = Math.max(Math.abs(targetX - centerX), Math.abs(targetZ - centerZ));
        if (steps == 0) {
            return;
        }
        for (int step = 6; step <= steps; step += 2) {
            double progress = step / (double) steps;
            int x = centerX + (int) Math.round((targetX - centerX) * progress);
            int z = centerZ + (int) Math.round((targetZ - centerZ) * progress);
            int y = surface(world, x, z) - 1;
            world.setBlockState(new BlockPos(x, y, z), Blocks.GRASS_PATH.getDefaultState(), 2);
            if (step % 6 == 0) {
                world.setBlockState(new BlockPos(x, y + 1, z), Blocks.TORCH.getDefaultState(), 2);
            }
        }
    }

    private void placeCliffBridges(World world, int centerX, int centerZ, long seed) {
        Random random = new Random(seed ^ 0x2D358DCCAA6C78A5L);
        for (int bridge = 0; bridge < 2; bridge++) {
            int x = centerX + (bridge == 0 ? -28 : 28);
            int z = centerZ + (random.nextBoolean() ? -2 : 2);
            int y = surface(world, x, z) - 1;
            for (int step = -5; step <= 5; step++) {
                int bridgeX = x + step;
                int bridgeY = surface(world, bridgeX, z) - 1;
                if (Math.abs(bridgeY - y) > 4) {
                    bridgeY = y;
                }
                world.setBlockState(new BlockPos(bridgeX, bridgeY, z),
                    Blocks.PLANKS.getDefaultState(), 2);
                world.setBlockState(new BlockPos(bridgeX, bridgeY + 1, z - 1),
                    Blocks.OAK_FENCE.getDefaultState(), 2);
                world.setBlockState(new BlockPos(bridgeX, bridgeY + 1, z + 1),
                    Blocks.OAK_FENCE.getDefaultState(), 2);
            }
        }
    }

    private void spawnVillagers(World world, int centerX, int centerZ, long seed) {
        Random random = new Random(seed ^ 0x6C8E9CF570932BD5L);
        int spawned = 0;
        for (int ring = 0; ring < 4 && spawned < 32; ring++) {
            int radius = 7 + ring * 4;
            int points = ring == 0 ? 8 : 8;
            for (int point = 0; point < points && spawned < 32; point++) {
                double angle = (Math.PI * 2.0 * point / points) + ring * 0.31;
                int x = centerX + (int) Math.round(Math.cos(angle) * radius);
                int z = centerZ + (int) Math.round(Math.sin(angle) * radius);
                int y = surface(world, x, z);

                EntityVillager villager = new EntityVillager(world);
                villager.setProfession(spawned % 5);
                villager.setLocationAndAngles(x + 0.5, y, z + 0.5,
                    random.nextFloat() * 360.0F, 0.0F);
                if (world.spawnEntity(villager)) {
                    spawned++;
                }
            }
        }
    }

    /**
     * Finds the nearest deterministic town site that passes the same biome
     * and terrain checks used by world generation. Searches up to 12 grid
     * cells in each direction (roughly 6,000 blocks).
     */
    public BlockPos findNearestTown(World world, BlockPos origin) {
        if (world.getWorldType() != ModernWorldType.INSTANCE
            || world.provider.getDimension() != 0
            || !PlainsVillageTemplates.hasMinimumBuildings()) {
            return null;
        }

        int originCellX = Math.floorDiv(origin.getX() >> 4, GRID_CHUNKS);
        int originCellZ = Math.floorDiv(origin.getZ() >> 4, GRID_CHUNKS);
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int dz = -12; dz <= 12; dz++) {
            for (int dx = -12; dx <= 12; dx++) {
                Candidate candidate = candidate(world.getSeed(),
                    originCellX + dx, originCellZ + dz);
                int centerX = (candidate.chunkX << 4) + 8;
                int centerZ = (candidate.chunkZ << 4) + 8;
                double distance = origin.distanceSq(centerX, origin.getY(), centerZ);

                if (distance >= nearestDistance || !isPlainsSite(world, centerX, centerZ)
                    || !hasSuitableFinishedTerrain(world, centerX, centerZ)) {
                    continue;
                }

                nearestDistance = distance;
                nearest = new BlockPos(centerX,
                    world.getHeight(new BlockPos(centerX, 0, centerZ)).getY(), centerZ);
            }
        }
        return nearest;
    }

    private Candidate candidate(long worldSeed, int cellX, int cellZ) {
        long seed = mix(worldSeed
            ^ ((long) cellX * 341873128712L)
            ^ ((long) cellZ * 132897987541L)
            ^ 0x5DEECE66DL);
        Random random = new Random(seed);
        int chunkX = cellX * GRID_CHUNKS + 4 + random.nextInt(GRID_CHUNKS - 8);
        int chunkZ = cellZ * GRID_CHUNKS + 4 + random.nextInt(GRID_CHUNKS - 8);
        return new Candidate(chunkX, chunkZ, seed);
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    private static final class Candidate {
        private final int chunkX;
        private final int chunkZ;
        private final long seed;

        private Candidate(int chunkX, int chunkZ, long seed) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.seed = seed;
        }
    }

    private static final class HousePlot {
        private final int offsetX;
        private final int offsetZ;
        private final Rotation rotation;

        private HousePlot(int offsetX, int offsetZ, Rotation rotation) {
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.rotation = rotation;
        }
    }

    private static final class Building {
        private final String template;
        private final int offsetX;
        private final int offsetZ;
        private final Rotation rotation;

        private Building(String template, int offsetX, int offsetZ, Rotation rotation) {
            this.template = template;
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.rotation = rotation;
        }
    }
}
