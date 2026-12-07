package com.topeagleservers.modernworldgeneration.world;

import java.util.List;
import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Adds a steady stream of slimes in slime chunks close to players.
 * Entities are inserted directly into the world, rather than through the
 * natural-spawn cycle, so the normal hostile-mob cap does not block them.
 */
public class SlimeChunkSpawnHandler {
    private static final int CHECK_INTERVAL = 10;
    private static final int SEARCH_RADIUS_CHUNKS = 1;
    private static final int MAX_LOCAL_SLIMES = 16;
    private static final int SPAWN_ATTEMPTS = 32;

    @SubscribeEvent
    public void onPlayerUpdate(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityPlayer)) {
            return;
        }

        EntityPlayer player = (EntityPlayer) event.getEntityLiving();
        World world = player.world;
        if (world.isRemote || player.isDead
            || world.getWorldInfo().getTerrainType() != ModernWorldType.INSTANCE
            || world.getTotalWorldTime() % CHECK_INTERVAL != 0) {
            return;
        }

        int centerChunkX = player.chunkCoordX;
        int centerChunkZ = player.chunkCoordZ;
        int minBlockX = (centerChunkX - SEARCH_RADIUS_CHUNKS) << 4;
        int minBlockZ = (centerChunkZ - SEARCH_RADIUS_CHUNKS) << 4;
        int maxBlockX = (centerChunkX + SEARCH_RADIUS_CHUNKS + 1) << 4;
        int maxBlockZ = (centerChunkZ + SEARCH_RADIUS_CHUNKS + 1) << 4;

        AxisAlignedBB area = new AxisAlignedBB(minBlockX, 0, minBlockZ,
            maxBlockX, 256, maxBlockZ);
        List<EntitySlime> nearby = world.getEntitiesWithinAABB(EntitySlime.class, area);
        if (nearby.size() >= MAX_LOCAL_SLIMES) {
            return;
        }

        // Choose among the nine chunks centred on this player's current chunk.
        int start = world.rand.nextInt(9);
        for (int offset = 0; offset < 9; offset++) {
            int index = (start + offset) % 9;
            int chunkX = centerChunkX - 1 + index % 3;
            int chunkZ = centerChunkZ - 1 + index / 3;
            if (!isSlimeChunk(world, chunkX, chunkZ)) {
                continue;
            }
            if (trySpawnInChunk(world, chunkX, chunkZ)) {
                return;
            }
        }
    }

    private boolean isSlimeChunk(World world, int chunkX, int chunkZ) {
        long seed = world.getSeed()
            + (long) (chunkX * chunkX * 4987142)
            + (long) (chunkX * 5947611)
            + (long) (chunkZ * chunkZ) * 4392871L
            + (long) (chunkZ * 389711);
        return new Random(seed ^ 987234911L).nextInt(10) == 0;
    }

    private static class SizedSlime extends EntitySlime {
        private SizedSlime(World world, int size) {
            super(world);
            setSlimeSize(size, true);
        }
    }

    private boolean trySpawnInChunk(World world, int chunkX, int chunkZ) {
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            int x = (chunkX << 4) + world.rand.nextInt(16);
            int z = (chunkZ << 4) + world.rand.nextInt(16);
            int y = 5 + world.rand.nextInt(35); // Slime-chunk spawning is below Y=40.
            BlockPos feet = new BlockPos(x, y, z);
            BlockPos floor = feet.down();

            if (!world.isBlockLoaded(feet) || !world.isBlockLoaded(feet.up())
                || !world.isAirBlock(feet) || !world.isAirBlock(feet.up())) {
                continue;
            }

            IBlockState floorState = world.getBlockState(floor);
            if (!floorState.isSideSolid(world, floor, EnumFacing.UP)) {
                continue;
            }

            EntitySlime slime = new SizedSlime(world, 1 + world.rand.nextInt(2));
            slime.setLocationAndAngles(x + 0.5D, y, z + 0.5D,
                world.rand.nextFloat() * 360.0F, 0.0F);
            if (!world.checkNoEntityCollision(slime.getEntityBoundingBox())
                || !world.getCollisionBoxes(slime, slime.getEntityBoundingBox()).isEmpty()) {
                continue;
            }
            return world.spawnEntity(slime);
        }
        return false;
    }
}
