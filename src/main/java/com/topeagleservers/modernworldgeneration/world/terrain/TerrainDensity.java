package com.topeagleservers.modernworldgeneration.world.terrain;

/**
 * Deterministic 3D terrain-density field.
 *
 * Positive density represents solid terrain; negative density represents air.
 * Large-scale 2D fields establish continents and mountain belts, while a
 * smaller 3D noise field adds volume-dependent detail to the terrain surface.
 */
public class TerrainDensity {
    private static final int MIN_TERRAIN_Y = 6;
    private static final int MAX_TERRAIN_Y = 255;

    private final long seed;

    public TerrainDensity(long seed) {
        this.seed = seed;
    }

    /**
     * Finds the highest solid point in the density field.
     *
     * Coarse four-block samples keep chunk generation reasonably efficient;
     * the final four-block interval is then checked one block at a time.
     */
    public int getSurfaceHeight(int x, int z) {
        for (int y = MAX_TERRAIN_Y - 3; y >= MIN_TERRAIN_Y; y -= 4) {
            if (sampleDensity(x, y, z) >= 0.0) {
                int upper = Math.min(MAX_TERRAIN_Y, y + 4);
                for (int refineY = upper; refineY >= y; refineY--) {
                    if (sampleDensity(x, refineY, z) >= 0.0) {
                        return refineY;
                    }
                }
                return y;
            }
        }
        return MIN_TERRAIN_Y;
    }

    /**
     * Density is positive below the terrain surface and negative above it.
     * Mountain mass is controlled by broad continental and ridge fields;
     * 3D detail prevents the surface from being a purely 2D height map.
     */
    public double sampleDensity(int x, int y, int z) {
        double continentalness = noise3D(x * 0.00042, 0.0, z * 0.00042, 0x13579BDFL);
        double erosion = noise3D(x * 0.00125, 0.0, z * 0.00125, 0x2468ACE0L);
        double mountainField = noise3D(x * 0.00068, 0.0, z * 0.00068, 0x5A5A5A5AL);
        double ridgeField = 1.0 - Math.abs(
            noise3D(x * 0.0017, 0.0, z * 0.0017, 0x6C8E9CF1L)
        );

        double mountainMask = smoothstep(-0.18, 0.52, mountainField);
        double ridges = Math.pow(clamp((ridgeField - 0.38) / 0.62, 0.0, 1.0), 1.4);

        double baseHeight = 69.0
            + continentalness * 22.0
            - erosion * 8.0
            + mountainMask * ridges * 112.0;

        double detail = noise3D(
            x * 0.012,
            y * 0.035,
            z * 0.012,
            0x4F1BBCDC1L
        );

        return baseHeight - y + detail * 14.0;
    }

    private double noise3D(double x, double y, double z, long salt) {
        int x0 = floor(x);
        int y0 = floor(y);
        int z0 = floor(z);
        double tx = fade(x - x0);
        double ty = fade(y - y0);
        double tz = fade(z - z0);

        double x00 = lerp(hash(x0, y0, z0, salt), hash(x0 + 1, y0, z0, salt), tx);
        double x10 = lerp(hash(x0, y0 + 1, z0, salt), hash(x0 + 1, y0 + 1, z0, salt), tx);
        double x01 = lerp(hash(x0, y0, z0 + 1, salt), hash(x0 + 1, y0, z0 + 1, salt), tx);
        double x11 = lerp(hash(x0, y0 + 1, z0 + 1, salt), hash(x0 + 1, y0 + 1, z0 + 1, salt), tx);

        return lerp(lerp(x00, x10, ty), lerp(x01, x11, ty), tz);
    }

    private double hash(int x, int y, int z, long salt) {
        long value = seed ^ salt;
        value ^= (long) x * 341873128712L;
        value ^= (long) y * 132897987541L;
        value ^= (long) z * 42317861L;
        value = (value ^ (value >>> 13)) * 1274126177L;
        value ^= value >>> 16;
        return ((value & 0xFFFFFFL) / 8388607.5) - 1.0;
    }

    private static int floor(double value) {
        int result = (int) value;
        return value < result ? result - 1 : result;
    }

    private static double fade(double value) {
        return value * value * value * (value * (value * 6.0 - 15.0) + 10.0);
    }

    private static double lerp(double a, double b, double amount) {
        return a + (b - a) * amount;
    }

    private static double clamp(double value, double minimum, double maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double t = clamp((value - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}
