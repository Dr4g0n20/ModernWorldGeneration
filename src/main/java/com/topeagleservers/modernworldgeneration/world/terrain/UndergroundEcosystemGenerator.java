package com.topeagleservers.modernworldgeneration.world.terrain;

import net.minecraft.block.Block;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import java.util.Random;

/**
 * Adds small, naturally clustered ecosystems to existing underground caves.
 * Only vanilla 1.12.2 blocks are used. Placement is restricted to open cave
 * spaces with natural stone floors/walls so generated structures are preserved.
 */
public class UndergroundEcosystemGenerator {
    private final World world;
    private final long seed;

    public UndergroundEcosystemGenerator(World world, long seed) {
        this.world = world;
        this.seed = seed;
    }

    public void generate(Chunk chunk, int chunkX, int chunkZ) {
        long chunkSeed = mix(seed
            ^ ((long) chunkX * 341873128712L)
            ^ ((long) chunkZ * 132897987541L)
            ^ 0x5BE0CD19137E2179L);
        Random random = new Random(chunkSeed);

        // A handful of independent patches keeps ecosystems occasional rather
        // than carpeting every cave floor.
        int patchAttempts = 9 + random.nextInt(7);
        for (int attempt = 0; attempt < patchAttempts; attempt++) {
            int x = (chunkX << 4) + random.nextInt(16);
            int z = (chunkZ << 4) + random.nextInt(16);
            int y = 10 + random.nextInt(49);
            BlockPos floor = new BlockPos(x, y, z);

            if (!isCaveFloor(chunk, floor) && !isSunlitPlantableFloor(chunk, floor)) {
                continue;
            }

            int radius = 2 + random.nextInt(4);
            int decorations = 8 + random.nextInt(17);
            boolean sunlit = hasDirectSkyAccess(chunk, floor.up());

            if (sunlit) {
                decorateSunlitPatch(chunk, floor, radius, random);
            }
            for (int i = 0; i < decorations; i++) {
                int px = x + random.nextInt(radius * 2 + 1) - radius;
                int pz = z + random.nextInt(radius * 2 + 1) - radius;
                if (px < (chunkX << 4) || px >= (chunkX << 4) + 16
                    || pz < (chunkZ << 4) || pz >= (chunkZ << 4) + 16) {
                    continue;
                }

                int py = findNearbyFloorY(chunk, px, y, pz);
                if (py < 0) {
                    continue;
                }

                BlockPos ground = new BlockPos(px, py, pz);
                BlockPos plant = ground.up();
                if (sunlit && hasDirectSkyAccess(chunk, plant)) {
                    placeSunlitPlant(chunk, ground, plant, random);
                } else if (random.nextInt(100) < 68) {
                    placeMushroom(chunk, plant, random);
                } else {
                    placeWallVine(chunk, plant, random);
                }
            }

            // A few cave pools receive lily pads, using the existing vanilla
            // water and waterlily blocks.
            if (random.nextInt(4) == 0) {
                decorateNearbyWater(chunk, chunkX, chunkZ, x, y, z, radius, random);
            }
        }
    }


    /**
     * Detects a genuine vertical opening to the sky. Only open shafts receive
     * sun-loving plants, while shaded caves retain their mushroom-and-vine character.
     */
    private boolean hasDirectSkyAccess(Chunk chunk, BlockPos pos) {
        for (int y = pos.getY(); y < 256; y++) {
            BlockPos check = new BlockPos(pos.getX(), y, pos.getZ());
            if (chunk.getBlockState(check).getBlock() != Blocks.AIR) {
                return false;
            }
        }
        return true;
    }

    private void decorateSunlitPatch(Chunk chunk, BlockPos center, int radius, Random random) {
        int attempts = 5 + random.nextInt(8);
        for (int i = 0; i < attempts; i++) {
            int x = center.getX() + random.nextInt(radius * 2 + 1) - radius;
            int z = center.getZ() + random.nextInt(radius * 2 + 1) - radius;
            BlockPos ground = new BlockPos(x, center.getY(), z);
            if (!isSunlitPlantableFloor(chunk, ground)) {
                continue;
            }
            placeSunlitPlant(chunk, ground, ground.up(), random);
        }
    }

    private boolean isSunlitPlantableFloor(Chunk chunk, BlockPos ground) {
        return isNaturalGround(chunk.getBlockState(ground).getBlock())
            && chunk.getBlockState(ground.up()).getBlock() == Blocks.AIR
            && chunk.getBlockState(ground.up(2)).getBlock() == Blocks.AIR
            && hasDirectSkyAccess(chunk, ground.up());
    }

    private void placeSunlitPlant(Chunk chunk, BlockPos ground, BlockPos plant, Random random) {
        if (plant.getY() >= 250
            || chunk.getBlockState(plant).getBlock() != Blocks.AIR
            || chunk.getBlockState(plant.up()).getBlock() != Blocks.AIR
            || !hasDirectSkyAccess(chunk, plant)) {
            return;
        }

        Block groundBlock = chunk.getBlockState(ground).getBlock();
        if (!isNaturalGround(groundBlock)) {
            return;
        }

        if (groundBlock == Blocks.STONE || groundBlock == Blocks.GRAVEL
            || groundBlock == Blocks.SAND) {
            chunk.setBlockState(ground, Blocks.DIRT.getDefaultState());
        }
        chunk.setBlockState(ground, Blocks.GRASS.getDefaultState());

        int choice = random.nextInt(10);
        if (choice < 5) {
            BlockTallGrass.EnumType type = random.nextInt(4) == 0
                ? BlockTallGrass.EnumType.FERN : BlockTallGrass.EnumType.GRASS;
            chunk.setBlockState(plant,
                Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, type));
        } else if (choice < 8) {
            chunk.setBlockState(plant, Blocks.YELLOW_FLOWER.getDefaultState());
        } else {
            chunk.setBlockState(plant, Blocks.RED_FLOWER.getDefaultState());
        }
    }

    private boolean isCaveFloor(Chunk chunk, BlockPos floor) {
        Block ground = chunk.getBlockState(floor).getBlock();
        if (!isNaturalGround(ground) || chunk.getBlockState(floor.up()).getBlock() != Blocks.AIR
            || chunk.getBlockState(floor.up(2)).getBlock() != Blocks.AIR) {
            return false;
        }

        // Require an underground roof nearby, avoiding surface vegetation.
        for (int distance = 2; distance <= 7; distance++) {
            Block ceiling = chunk.getBlockState(floor.up(distance)).getBlock();
            if (ceiling != Blocks.AIR) {
                return isNaturalGround(ceiling) || ceiling == Blocks.STONE
                    || ceiling == Blocks.GRAVEL;
            }
        }
        return false;
    }

    private int findNearbyFloorY(Chunk chunk, int x, int centerY, int z) {
        for (int offset = 0; offset <= 5; offset++) {
            int[] candidates = offset == 0
                ? new int[] {centerY}
                : new int[] {centerY + offset, centerY - offset};
            for (int y : candidates) {
                if (y < 8 || y > 62) {
                    continue;
                }
                if (isCaveFloor(chunk, new BlockPos(x, y, z))) {
                    return y;
                }
            }
        }
        return -1;
    }

    private void placeMushroom(Chunk chunk, BlockPos pos, Random random) {
        if (chunk.getBlockState(pos).getBlock() != Blocks.AIR
            || chunk.getBlockState(pos.up()).getBlock() != Blocks.AIR) {
            return;
        }

        BlockPos ground = pos.down();
        Block groundBlock = chunk.getBlockState(ground).getBlock();
        if (!isNaturalGround(groundBlock)) {
            return;
        }

        // Mycelium is used sparingly to make distinct mushroom-grove patches.
        if (random.nextInt(12) == 0 && groundBlock == Blocks.STONE) {
            chunk.setBlockState(ground, Blocks.MYCELIUM.getDefaultState());
        }

        Block mushroom = random.nextBoolean() ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM;
        chunk.setBlockState(pos, mushroom.getDefaultState());
    }

    private void placeWallVine(Chunk chunk, BlockPos pos, Random random) {
        if (chunk.getBlockState(pos).getBlock() != Blocks.AIR) {
            return;
        }

        EnumFacing[] directions = EnumFacing.HORIZONTALS;
        for (int i = 0; i < directions.length; i++) {
            EnumFacing direction = directions[random.nextInt(directions.length)];
            BlockPos support = pos.offset(direction);
            if (chunk.getBlockState(support).isSideSolid(world, support, direction.getOpposite())) {
                BlockVine vine = (BlockVine) Blocks.VINE;
                chunk.setBlockState(pos, vine.getDefaultState()
                    .withProperty(vine.getPropertyFor(direction.getOpposite()), true));
                return;
            }
        }
    }

    private void decorateNearbyWater(Chunk chunk, int chunkX, int chunkZ,
                                     int centerX, int centerY, int centerZ,
                                     int radius, Random random) {
        int startX = chunkX << 4;
        int startZ = chunkZ << 4;
        for (int i = 0; i < radius * 3; i++) {
            int x = centerX + random.nextInt(radius * 2 + 1) - radius;
            int z = centerZ + random.nextInt(radius * 2 + 1) - radius;
            int y = centerY + random.nextInt(7) - 3;
            if (x < startX || x >= startX + 16 || z < startZ || z >= startZ + 16
                || y < 8 || y > 62) {
                continue;
            }

            BlockPos water = new BlockPos(x, y, z);
            BlockPos surface = water.up();
            if (chunk.getBlockState(water).getBlock() == Blocks.WATER
                && chunk.getBlockState(surface).getBlock() == Blocks.AIR
                && chunk.getBlockState(surface.up()).getBlock() == Blocks.AIR) {
                chunk.setBlockState(surface, Blocks.WATERLILY.getDefaultState());
                return;
            }
        }
    }

    private boolean isNaturalGround(Block block) {
        return block == Blocks.STONE || block == Blocks.DIRT
            || block == Blocks.GRAVEL || block == Blocks.MYCELIUM
            || block == Blocks.GRASS || block == Blocks.SAND;
    }

    private static long mix(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
