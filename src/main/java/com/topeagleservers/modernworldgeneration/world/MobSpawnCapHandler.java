package com.topeagleservers.modernworldgeneration.world;

import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Applies a separate natural-spawn limit to each mob class around each player.
 *
 * Forge only fires CheckSpawn for natural world spawning and mob spawners.
 * Spawners are explicitly exempted; command-created entities do not pass
 * through this event and are therefore unaffected.
 */
public class MobSpawnCapHandler {
    private static int hostileCap = 12;
    private static int passiveCap = 12;
    private static int playerRadius = 128;

    public static void configure(int hostile, int passive, int radius) {
        hostileCap = Math.max(0, hostile);
        passiveCap = Math.max(0, passive);
        playerRadius = Math.max(16, radius);
    }

    @SubscribeEvent
    public void onCheckSpawn(LivingSpawnEvent.CheckSpawn event) {
        // Mob spawners are intentionally exempt from the natural-spawn caps.
        if (event.isSpawner() || event.getSpawner() != null) {
            return;
        }

        EntityLiving spawning = (EntityLiving) event.getEntityLiving();
        int cap = spawning instanceof IMob ? hostileCap : passiveCap;
        if (cap <= 0) {
            return;
        }

        EntityPlayer nearestPlayer = null;
        double nearestDistance = (double) playerRadius * playerRadius;
        for (EntityPlayer player : event.getWorld().playerEntities) {
            double distance = player.getDistanceSq(event.getX(), event.getY(), event.getZ());
            if (distance <= nearestDistance) {
                nearestDistance = distance;
                nearestPlayer = player;
            }
        }

        // Vanilla does not naturally spawn mobs without a nearby player.
        if (nearestPlayer == null) {
            return;
        }

        double r = playerRadius;
        AxisAlignedBB area = new AxisAlignedBB(
            nearestPlayer.posX - r, nearestPlayer.posY - r, nearestPlayer.posZ - r,
            nearestPlayer.posX + r, nearestPlayer.posY + r, nearestPlayer.posZ + r
        );

        int count = 0;
        List<EntityLiving> nearby = event.getWorld().getEntitiesWithinAABB(EntityLiving.class, area);
        for (EntityLiving existing : nearby) {
            if (existing.getClass() == spawning.getClass()) {
                count++;
                if (count >= cap) {
                    event.setResult(Event.Result.DENY);
                    return;
                }
            }
        }
    }
}
