package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.block.Block;
import net.minecraft.init.Biomes;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * Replaces a percentage of stone exposed to air with naturally distributed
 * vanilla ores. The chance is applied per exposed stone block; ore selection
 * uses the normal 1.12.2 height bands and relative generation weights.
 */
public class ExposedOreGenerator {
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

        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        for (int y = 1; y < 255; y++) {
            float chance = y < 63 ? 0.15F : 0.05F;
            for (int z = startZ; z < startZ + 16; z++) {
                for (int x = startX; x < startX + 16; x++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (world.getBlockState(pos).getBlock() != Blocks.STONE
                        || !isExposedToAir(pos) || random.nextFloat() >= chance) {
                        continue;
                    }

                    Block ore = chooseOre(pos, y, random);
                    if (ore != null) {
                        world.setBlockState(pos, ore.getDefaultState(), 2);
                    }
                }
            }
        }
    }

    private boolean isExposedToAir(BlockPos pos) {
        return world.isAirBlock(pos.up()) || world.isAirBlock(pos.down())
            || world.isAirBlock(pos.north()) || world.isAirBlock(pos.south())
            || world.isAirBlock(pos.east()) || world.isAirBlock(pos.west());
    }

    private Block chooseOre(BlockPos pos, int y, Random random) {
        int coalWeight = y <= 127 ? 20 : 0;
        int ironWeight = y <= 63 ? 20 : 0;
        int goldWeight = y <= 31 ? 2 : 0;
        int redstoneWeight = y <= 15 ? 8 : 0;
        int diamondWeight = y <= 15 ? 1 : 0;
        int lapisWeight = y <= 32 ? Math.max(0, 16 - Math.abs(y - 16)) : 0;

        boolean extremeHills = world.getBiome(pos) == Biomes.EXTREME_HILLS
            || world.getBiome(pos) == Biomes.EXTREME_HILLS_WITH_TREES;
        int emeraldWeight = extremeHills && y >= 4 && y <= 31 ? 1 : 0;

        int total = coalWeight + ironWeight + goldWeight + redstoneWeight
            + diamondWeight + lapisWeight + emeraldWeight;
        if (total == 0) {
            return null;
        }

        int roll = random.nextInt(total);
        if ((roll -= coalWeight) < 0) return Blocks.COAL_ORE;
        if ((roll -= ironWeight) < 0) return Blocks.IRON_ORE;
        if ((roll -= goldWeight) < 0) return Blocks.GOLD_ORE;
        if ((roll -= redstoneWeight) < 0) return Blocks.REDSTONE_ORE;
        if ((roll -= diamondWeight) < 0) return Blocks.DIAMOND_ORE;
        if ((roll -= lapisWeight) < 0) return Blocks.LAPIS_ORE;
        if (roll < emeraldWeight) return Blocks.EMERALD_ORE;
        return null;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
