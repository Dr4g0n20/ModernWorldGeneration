package com.topeagleservers.modernworldgeneration.world;

import java.util.List;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Makes villages more lively without changing vanilla entity classes.
 * Adults occasionally produce a baby without food, and small villages can
 * support iron golems with fewer villagers than vanilla village mechanics.
 */
public class VillageLifeHandler {
    private static final int CHECK_INTERVAL = 20;
    private static final int NATURAL_BABY_CHANCE = 1200;
    private static final int GOLEM_CHANCE = 1200;
    private static final int BREEDING_COOLDOWN = 3600;
    private static final int MAX_GOLEMS = 4;

    @SubscribeEvent
    public void onVillagerUpdate(LivingEvent.LivingUpdateEvent event) {
        if (!(event.getEntityLiving() instanceof EntityVillager)) {
            return;
        }

        EntityVillager villager = (EntityVillager) event.getEntityLiving();
        World world = villager.world;
        if (world.isRemote || villager.isDead || villager.getGrowingAge() != 0
            || world.getTotalWorldTime() % CHECK_INTERVAL != 0) {
            return;
        }

        AxisAlignedBB area = villager.getEntityBoundingBox().grow(16.0D, 8.0D, 16.0D);
        List<EntityVillager> villagers = world.getEntitiesWithinAABB(EntityVillager.class, area);

        // A small independent chance gives villages new residents even when
        // the villagers have no food available.
        if (villagers.size() >= 2 && world.rand.nextInt(NATURAL_BABY_CHANCE) == 0) {
            EntityVillager baby = new EntityVillager(world);
            baby.setProfession(villager.getProfession());
            baby.setGrowingAge(-24000);
            baby.setLocationAndAngles(villager.posX + 0.5D, villager.posY,
                villager.posZ + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
            if (world.spawnEntity(baby)) {
                villager.setGrowingAge(BREEDING_COOLDOWN);
                EntityVillager otherParent = null;
                for (EntityVillager nearby : villagers) {
                    if (nearby != villager && nearby.getGrowingAge() == 0) {
                        otherParent = nearby;
                        break;
                    }
                }
                if (otherParent != null) {
                    otherParent.setGrowingAge(BREEDING_COOLDOWN);
                }
            }
        }

        // Three villagers are enough to begin supporting a golem. The cap
        // scales with population so small villages do not become overcrowded.
        if (villagers.size() < 2 || world.rand.nextInt(GOLEM_CHANCE) != 0) {
            return;
        }

        int golemLimit = Math.min(MAX_GOLEMS, Math.max(1, villagers.size() / 2));
        List<EntityIronGolem> golems = world.getEntitiesWithinAABB(
            EntityIronGolem.class, area);
        if (golems.size() >= golemLimit) {
            return;
        }

        for (int attempt = 0; attempt < 8; attempt++) {
            int x = (int) Math.floor(villager.posX) + world.rand.nextInt(17) - 8;
            int z = (int) Math.floor(villager.posZ) + world.rand.nextInt(17) - 8;
            BlockPos spawnPos = world.getHeight(new BlockPos(x, 0, z));
            BlockPos floorPos = spawnPos.down();

            if (!world.isAirBlock(spawnPos) || !world.isAirBlock(spawnPos.up())
                || !world.getBlockState(floorPos).isSideSolid(world, floorPos, EnumFacing.UP)) {
                continue;
            }

            EntityIronGolem golem = new EntityIronGolem(world);
            golem.setPlayerCreated(false);
            golem.setLocationAndAngles(spawnPos.getX() + 0.5D, spawnPos.getY(),
                spawnPos.getZ() + 0.5D, world.rand.nextFloat() * 360.0F, 0.0F);
            if (world.spawnEntity(golem)) {
                return;
            }
        }
    }
}
