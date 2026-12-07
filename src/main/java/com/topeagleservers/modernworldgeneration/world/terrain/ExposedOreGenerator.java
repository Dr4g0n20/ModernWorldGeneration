package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.block.Block;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Generates connected ore veins on stone exposed to air.
 *
 * The target is calculated from the number of eligible exposed stone blocks:
 * 15% below sea level and 5% at/above sea level. Each ore keeps its vanilla
 * 1.12-era height limits and relative attempt weighting. A calculated number
 * of algorithmic vein sources then grows connected clusters through adjacent
 * exposed stone. No custom source blocks are placed in the world.
 */
public class ExposedOreGenerator {
    private enum Ore {
        COAL(Blocks.COAL_ORE, 8, 16, 20),
        IRON(Blocks.IRON_ORE, 5, 9, 20),
        GOLD(Blocks.GOLD_ORE, 4, 8, 2),
        REDSTONE(Blocks.REDSTONE_ORE, 5, 9, 8),
        DIAMOND(Blocks.DIAMOND_ORE, 4, 8, 1),
        LAPIS(Blocks.LAPIS_ORE, 4, 7, 1),
        EMERALD(Blocks.EMERALD_ORE, 1, 1, 1);

        private final Block block;
        private final int minVein;
        private final int maxVein;
        private final int baseWeight;

        Ore(Block block, int minVein, int maxVein, int baseWeight) {
            this.block = block;
            this.minVein = minVein;
            this.maxVein = maxVein;
            this.baseWeight = baseWeight;
        }

        int weightAt(BlockPos pos, int y, World world) {
            switch (this) {
                case COAL:
                    return y <= 127 ? baseWeight : 0;
                case IRON:
                    return y <= 63 ? baseWeight : 0;
                case GOLD:
                    return y <= 31 ? baseWeight : 0;
                case REDSTONE:
                case DIAMOND:
                    return y <= 15 ? baseWeight : 0;
                case LAPIS:
                    return y <= 32 ? Math.max(0, 16 - Math.abs(y - 16)) : 0;
                case EMERALD:
                    boolean extremeHills = world.getBiome(pos) == Biomes.EXTREME_HILLS
                        || world.getBiome(pos) == Biomes.EXTREME_HILLS_WITH_TREES;
                    return extremeHills && y >= 4 && y <= 31 ? baseWeight : 0;
                default:
                    return 0;
            }
        }

        int averageVeinSize() {
            return (minVein + maxVein) / 2;
        }
    }

    private final World world;
    private final long seed;

    public ExposedOreGenerator(World world, long seed) {
        this.world = world;
        this.seed = seed;
    }

    public void generate(int chunkX, int chunkZ) {
        Random random = new Random(mix(seed
            ^ ((long) chunkX * 341873128712L)
            ^ ((long) chunkZ * 132897987541L)
            ^ 0x6C44198C4A475817L));

        List<BlockPos> exposedStone = collectExposedStone(chunkX, chunkZ);
        if (exposedStone.isEmpty()) {
            return;
        }

        Map<Ore, Integer> targets = calculateOreTargets(exposedStone);
        Set<BlockPos> available = new HashSet<BlockPos>(exposedStone);

        // Process the rarer ores first so common veins cannot consume all of
        // the small, low-altitude regions where those ores are permitted.
        Ore[] order = {Ore.EMERALD, Ore.DIAMOND, Ore.LAPIS, Ore.REDSTONE,
            Ore.GOLD, Ore.IRON, Ore.COAL};

        for (Ore ore : order) {
            int target = targets.containsKey(ore) ? targets.get(ore) : 0;
            if (target > 0) {
                growOreVeins(ore, target, available, random);
            }
        }
    }

    private List<BlockPos> collectExposedStone(int chunkX, int chunkZ) {
        List<BlockPos> result = new ArrayList<BlockPos>();
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;

        for (int y = 1; y < 255; y++) {
            for (int z = startZ; z < startZ + 16; z++) {
                for (int x = startX; x < startX + 16; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.getBlockState(pos).getBlock() == Blocks.STONE
                        && isExposedToAir(pos) && totalWeightAt(pos, y) > 0) {
                        result.add(pos);
                    }
                }
            }
        }
        return result;
    }

    /**
     * Splits the requested ore-block total between ore types using their
     * relative vanilla generation weights at each candidate's height.
     */
    private Map<Ore, Integer> calculateOreTargets(List<BlockPos> candidates) {
        Map<Ore, Double> expected = new EnumMap<Ore, Double>(Ore.class);
        for (Ore ore : Ore.values()) {
            expected.put(ore, 0.0D);
        }

        for (BlockPos pos : candidates) {
            int y = pos.getY();
            int totalWeight = totalWeightAt(pos, y);
            if (totalWeight <= 0) {
                continue;
            }

            double targetChance = y < 63 ? 0.15D : 0.05D;
            for (Ore ore : Ore.values()) {
                int weight = ore.weightAt(pos, y, world);
                if (weight > 0) {
                    double current = expected.get(ore);
                    expected.put(ore, current + targetChance * weight / totalWeight);
                }
            }
        }

        Map<Ore, Integer> targets = new EnumMap<Ore, Integer>(Ore.class);
        for (Ore ore : Ore.values()) {
            targets.put(ore, (int) Math.round(expected.get(ore)));
        }
        return targets;
    }

    private void growOreVeins(Ore ore, int targetBlocks, Set<BlockPos> available,
                              Random random) {
        int average = Math.max(1, ore.averageVeinSize());
        int plannedSources = Math.max(1, (int) Math.ceil(targetBlocks / (double) average));
        int placed = 0;

        // The expected average vein size determines the initial source count.
        // If geology leaves a source isolated, additional sources are used to
        // approach the requested block total without breaking vein connectivity.
        for (int source = 0; source < plannedSources && placed < targetBlocks; source++) {
            int sourcesLeft = plannedSources - source;
            int desired = Math.max(1, (int) Math.ceil((targetBlocks - placed) / (double) sourcesLeft));
            desired = Math.min(ore.maxVein, Math.max(ore.minVein, desired));
            desired = Math.min(desired, targetBlocks - placed);
            placed += growOneVein(ore, desired, available, random);
        }

        while (placed < targetBlocks) {
            BlockPos source = findAvailableSource(ore, available, random);
            if (source == null) {
                break;
            }
            int desired = Math.min(targetBlocks - placed,
                ore.minVein + random.nextInt(ore.maxVein - ore.minVein + 1));
            int grown = growFromSource(ore, source, desired, available, random);
            placed += grown;
        }
    }

    private int growOneVein(Ore ore, int desiredSize, Set<BlockPos> available, Random random) {
        BlockPos source = findAvailableSource(ore, available, random);
        if (source == null) {
            return 0;
        }
        return growFromSource(ore, source, desiredSize, available, random);
    }

    private BlockPos findAvailableSource(Ore ore, Set<BlockPos> available, Random random) {
        if (available.isEmpty()) {
            return null;
        }

        // Random probing is cheap for normal chunk candidate counts. The
        // fallback scan guarantees we don't miss a valid source by chance.
        List<BlockPos> snapshot = new ArrayList<BlockPos>(available);
        for (int attempt = 0; attempt < 48 && !snapshot.isEmpty(); attempt++) {
            BlockPos pos = snapshot.get(random.nextInt(snapshot.size()));
            if (ore.weightAt(pos, pos.getY(), world) > 0) {
                return pos;
            }
        }
        for (BlockPos pos : available) {
            if (ore.weightAt(pos, pos.getY(), world) > 0) {
                return pos;
            }
        }
        return null;
    }

    private int growFromSource(Ore ore, BlockPos source, int desiredSize,
                               Set<BlockPos> available, Random random) {
        List<BlockPos> frontier = new ArrayList<BlockPos>();
        Set<BlockPos> queued = new HashSet<BlockPos>();
        int placed = 0;

        available.remove(source);
        world.setBlockState(source, ore.block.getDefaultState(), 2);
        placed++;
        addNeighbours(source, ore, available, frontier, queued);

        while (placed < desiredSize && !frontier.isEmpty()) {
            int index = random.nextInt(frontier.size());
            BlockPos next = frontier.remove(index);
            queued.remove(next);
            if (!available.remove(next)) {
                continue;
            }

            world.setBlockState(next, ore.block.getDefaultState(), 2);
            placed++;
            addNeighbours(next, ore, available, frontier, queued);
        }
        return placed;
    }

    private void addNeighbours(BlockPos pos, Ore ore, Set<BlockPos> available,
                               List<BlockPos> frontier, Set<BlockPos> queued) {
        addIfEligible(pos.up(), ore, available, frontier, queued);
        addIfEligible(pos.down(), ore, available, frontier, queued);
        addIfEligible(pos.north(), ore, available, frontier, queued);
        addIfEligible(pos.south(), ore, available, frontier, queued);
        addIfEligible(pos.east(), ore, available, frontier, queued);
        addIfEligible(pos.west(), ore, available, frontier, queued);
    }

    private void addIfEligible(BlockPos pos, Ore ore, Set<BlockPos> available,
                               List<BlockPos> frontier, Set<BlockPos> queued) {
        if (available.contains(pos) && ore.weightAt(pos, pos.getY(), world) > 0
            && queued.add(pos)) {
            frontier.add(pos);
        }
    }

    private int totalWeightAt(BlockPos pos, int y) {
        int total = 0;
        for (Ore ore : Ore.values()) {
            total += ore.weightAt(pos, y, world);
        }
        return total;
    }

    private boolean isExposedToAir(BlockPos pos) {
        return world.isAirBlock(pos.up()) || world.isAirBlock(pos.down())
            || world.isAirBlock(pos.north()) || world.isAirBlock(pos.south())
            || world.isAirBlock(pos.east()) || world.isAirBlock(pos.west());
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
