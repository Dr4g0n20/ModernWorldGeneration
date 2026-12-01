package com.topeagleservers.modernworldgeneration.world;

import com.topeagleservers.modernworldgeneration.world.biome.ModernBiomeProvider;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeProvider;
import com.topeagleservers.modernworldgeneration.world.terrain.ModernChunkGenerator;
import net.minecraft.world.gen.IChunkGenerator;

/** World type that selects ModernWorldGeneration's biome and terrain systems. */
public class ModernWorldType extends WorldType {
    public static final ModernWorldType INSTANCE = new ModernWorldType();

    private ModernWorldType() {
        super("Modern World Generation");
    }

    @Override
    public BiomeProvider getBiomeProvider(World world) {
        return new ModernBiomeProvider(world.getWorldInfo());
    }

    @Override
    public IChunkGenerator getChunkGenerator(World world, String generatorOptions) {
        return new ModernChunkGenerator(world, world.getSeed(), true, generatorOptions);
    }
}
