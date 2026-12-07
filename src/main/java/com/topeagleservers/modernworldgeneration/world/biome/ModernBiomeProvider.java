package com.topeagleservers.modernworldgeneration.world.biome;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeProvider;
import net.minecraft.init.Biomes;
import net.minecraft.world.storage.WorldInfo;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Deterministic, large-region biome placement inspired by modern climate-based
 * world generation. It deliberately uses only biomes already present in 1.12.2.
 */
public class ModernBiomeProvider extends BiomeProvider {
    private final long seed;
    private final List<Biome> spawnBiomes = Arrays.asList(
        Biomes.PLAINS, Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.TAIGA,
        Biomes.SAVANNA
    );

    public ModernBiomeProvider(WorldInfo info) {
        super(info);
        this.seed = info.getSeed();
    }

    @Override
    public Biome getBiome(BlockPos pos) {
        return biomeAt(pos.getX(), pos.getZ());
    }

    @Override
    public Biome getBiome(BlockPos pos, Biome defaultBiome) {
        Biome biome = biomeAt(pos.getX(), pos.getZ());
        return biome == null ? defaultBiome : biome;
    }

    @Override
    public Biome[] getBiomesForGeneration(@Nullable Biome[] reuse, int x, int z, int width, int height) {
        Biome[] result = reuse != null && reuse.length >= width * height
            ? reuse : new Biome[width * height];
        for (int dz = 0; dz < height; dz++) {
            for (int dx = 0; dx < width; dx++) {
                // Generation biomes are sampled at quarter block resolution.
                result[dx + dz * width] = biomeAt((x + dx) * 4, (z + dz) * 4);
            }
        }
        return result;
    }

    @Override
    public Biome[] getBiomes(@Nullable Biome[] reuse, int x, int z, int width, int depth) {
        return getBiomes(reuse, x, z, width, depth, true);
    }

    @Override
    public Biome[] getBiomes(@Nullable Biome[] reuse, int x, int z, int width, int depth, boolean cacheFlag) {
        Biome[] result = reuse != null && reuse.length >= width * depth
            ? reuse : new Biome[width * depth];
        for (int dz = 0; dz < depth; dz++) {
            for (int dx = 0; dx < width; dx++) {
                result[dx + dz * width] = biomeAt(x + dx, z + dz);
            }
        }
        return result;
    }

    @Override
    public List<Biome> getBiomesToSpawnIn() {
        return spawnBiomes;
    }

    @Override
    public boolean areBiomesViable(int x, int z, int radius, List<Biome> allowed) {
        int step = Math.max(4, radius / 8);
        for (int dz = -radius; dz <= radius; dz += step) {
            for (int dx = -radius; dx <= radius; dx += step) {
                if (!allowed.contains(biomeAt(x + dx, z + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    @Override
    public BlockPos findBiomePosition(int x, int z, int range, List<Biome> biomes, Random random) {
        // Use bounded random probes: structure biome searches can cover thousands
        // of blocks, so scanning every point would be unnecessarily expensive.
        for (int attempt = 0; attempt < 96; attempt++) {
            int sampleX = x + random.nextInt(range * 2 + 1) - range;
            int sampleZ = z + random.nextInt(range * 2 + 1) - range;
            if (biomes.contains(biomeAt(sampleX, sampleZ))) {
                return new BlockPos(sampleX, 0, sampleZ);
            }
        }
        return null;
    }

    private Biome biomeAt(int x, int z) {
        // Low-frequency fields create broad climate zones instead of tiny biome patches.
        double continental = octaveNoise(x, z, 0.00075, 3, 0.52);
        double temperature = octaveNoise(x + 19000, z - 7000, 0.00055, 3, 0.5);
        double humidity = octaveNoise(x - 11000, z + 23000, 0.00062, 3, 0.5);
        double ruggedness = octaveNoise(x + 47000, z + 31000, 0.0018, 2, 0.5);

        // Broad oceans and coastlines.
        if (continental < -0.22) {
            return continental < -0.48 ? Biomes.DEEP_OCEAN : Biomes.OCEAN;
        }
        if (continental < -0.12) {
            return temperature < -0.25 ? Biomes.COLD_BEACH : Biomes.BEACH;
        }

        // Climate bands, with rugged regions favouring mountain biomes.
        if (ruggedness > 0.38 && continental > 0.05) {
            return temperature < -0.28 ? Biomes.ICE_MOUNTAINS : Biomes.EXTREME_HILLS;
        }
        if (temperature < -0.42) {
            return humidity > 0.05 ? Biomes.COLD_TAIGA : Biomes.ICE_PLAINS;
        }
        if (temperature < -0.18) {
            return humidity > 0.0 ? Biomes.TAIGA : Biomes.EXTREME_HILLS;
        }
        if (temperature > 0.48) {
            if (humidity < -0.12) return Biomes.DESERT;
            if (humidity < 0.18) return Biomes.SAVANNA;
            return Biomes.JUNGLE;
        }
        if (humidity > 0.42) return Biomes.ROOFED_FOREST;
        if (humidity > 0.12) return Biomes.FOREST;
        if (humidity < -0.42) return Biomes.PLAINS;
        if (humidity < -0.08) return Biomes.BIRCH_FOREST;
        return Biomes.PLAINS;
    }

    private double octaveNoise(double x, double z, double scale, int octaves, double persistence) {
        double total = 0.0;
        double amplitude = 1.0;
        double frequency = scale;
        double normalizer = 0.0;
        for (int octave = 0; octave < octaves; octave++) {
            total += valueNoise(x * frequency, z * frequency, seed + octave * 341873128712L) * amplitude;
            normalizer += amplitude;
            amplitude *= persistence;
            frequency *= 2.0;
        }
        return total / normalizer;
    }

    private double valueNoise(double x, double z, long salt) {
        int x0 = floor(x);
        int z0 = floor(z);
        double tx = fade(x - x0);
        double tz = fade(z - z0);
        double a = randomValue(x0, z0, salt);
        double b = randomValue(x0 + 1, z0, salt);
        double c = randomValue(x0, z0 + 1, salt);
        double d = randomValue(x0 + 1, z0 + 1, salt);
        return lerp(lerp(a, b, tx), lerp(c, d, tx), tz);
    }

    private double randomValue(int x, int z, long salt) {
        long value = seed ^ salt;
        value ^= (long) x * 341873128712L;
        value ^= (long) z * 132897987541L;
        value = (value ^ (value >>> 13)) * 1274126177L;
        value ^= value >>> 16;
        return ((value & 0xFFFFFFL) / 8388607.5) - 1.0;
    }

    private static int floor(double value) {
        int i = (int) value;
        return value < i ? i - 1 : i;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double amount) {
        return a + (b - a) * amount;
    }
}
