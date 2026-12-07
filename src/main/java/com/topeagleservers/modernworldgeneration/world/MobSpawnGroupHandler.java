package com.topeagleservers.modernworldgeneration.world;

import net.minecraft.entity.EnumCreatureType;
import net.minecraft.world.biome.Biome;

/**
 * Adjusts vanilla biome spawn-list pack sizes to create more natural-looking
 * groups. Creature, water-creature and ambient packs target six; hostile
 * monster packs target four.
 */
public final class MobSpawnGroupHandler {
    private MobSpawnGroupHandler() {
    }

    public static void applyGroupSizes() {
        for (Biome biome : Biome.REGISTRY) {
            setGroupSize(biome, EnumCreatureType.CREATURE, 6);
            setGroupSize(biome, EnumCreatureType.WATER_CREATURE, 6);
            setGroupSize(biome, EnumCreatureType.AMBIENT, 6);
            setGroupSize(biome, EnumCreatureType.MONSTER, 4);
        }
    }

    private static void setGroupSize(Biome biome, EnumCreatureType creatureType, int size) {
        for (Biome.SpawnListEntry entry : biome.getSpawnableList(creatureType)) {
            entry.minGroupCount = size;
            entry.maxGroupCount = size;
        }
    }
}
