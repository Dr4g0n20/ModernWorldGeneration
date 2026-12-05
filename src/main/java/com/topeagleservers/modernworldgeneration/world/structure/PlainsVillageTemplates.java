package com.topeagleservers.modernworldgeneration.world.structure;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import net.minecraft.nbt.NBTTagIntArray;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.gen.structure.template.Template;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Loads converted plains-village templates from the server's config folder. */
public final class PlainsVillageTemplates {
    private static File root;
    private static final Map<String, Template> CACHE = new HashMap<String, Template>();
    private static int loadedCount = -1;

    private PlainsVillageTemplates() {
    }

    public static synchronized void configure(File directory) {
        root = directory;
        CACHE.clear();
        loadedCount = -1;
        if (!root.exists()) {
            root.mkdirs();
        }
    }

    public static synchronized boolean hasMinimumBuildings() {
        int available = 0;
        for (int i = 1; i <= 8; i++) {
            if (get("houses/plains_small_house_" + i) != null) {
                available++;
            }
        }
        loadedCount = available;
        return available >= 4;
    }

    public static synchronized Template get(String relativeName) {
        if (root == null || relativeName == null || relativeName.contains("..")) {
            return null;
        }
        if (CACHE.containsKey(relativeName)) {
            return CACHE.get(relativeName);
        }

        File file = new File(root, relativeName + ".nbt");
        if (!file.isFile()) {
            // The first house is built in code as a 1.12.2-friendly adaptation.
            // Further buildings can be supplied as converted local NBT templates.
            if ("houses/plains_small_house_1".equals(relativeName)) {
                Template starter = createStarterHouse();
                CACHE.put(relativeName, starter);
                return starter;
            }
            CACHE.put(relativeName, null);
            return null;
        }

        try (InputStream input = new FileInputStream(file)) {
            NBTTagCompound tag = CompressedStreamTools.readCompressed(input);
            Template template = new Template();
            template.read(tag);
            CACHE.put(relativeName, template);
            return template;
        } catch (Exception exception) {
            CACHE.put(relativeName, null);
            return null;
        }
    }

    public static synchronized int getLoadedCount() {
        return loadedCount;
    }

    /**
     * Original 1.12.2-compatible starter house inspired by the modern plains
     * village palette and proportions. It deliberately uses native 1.12.2
     * blocks rather than depending on a modern client JAR.
     */
    private static Template createStarterHouse() {
        NBTTagCompound rootTag = new NBTTagCompound();
        rootTag.setTag("size", new NBTTagIntArray(new int[] {7, 7, 7}));

        NBTTagList palette = new NBTTagList();
        NBTTagList blocks = new NBTTagList();
        Map<String, Integer> paletteIds = new HashMap<String, Integer>();

        // Floor: cobblestone border, oak-plank interior and oak-log corners.
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                boolean corner = (x == 1 || x == 5) && (z == 1 || z == 5);
                boolean edge = x == 1 || x == 5 || z == 1 || z == 5;
                if (corner) {
                    addBlock(blocks, palette, paletteIds, x, 0, z,
                        "minecraft:log", "axis=y,variant=oak");
                } else if (edge) {
                    addBlock(blocks, palette, paletteIds, x, 0, z,
                        "minecraft:cobblestone", "");
                } else {
                    addBlock(blocks, palette, paletteIds, x, 0, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }
        addBlock(blocks, palette, paletteIds, 0, 0, 3,
            "minecraft:oak_stairs", "facing=east,half=bottom,shape=straight");

        // Three layers of walls, with oak-log corner posts and simple windows.
        for (int y = 1; y <= 3; y++) {
            for (int x = 1; x <= 5; x++) {
                for (int z = 1; z <= 5; z++) {
                    boolean edge = x == 1 || x == 5 || z == 1 || z == 5;
                    if (!edge) {
                        continue;
                    }
                    boolean corner = (x == 1 || x == 5) && (z == 1 || z == 5);
                    if (corner) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:log", "axis=y,variant=oak");
                    } else if (x == 1 && z == 3) {
                        // Leave the west-facing entrance open for the door.
                    } else if (y == 2 && ((x == 3 && z == 1)
                        || (x == 5 && z == 3) || (x == 3 && z == 5))) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:glass_pane", "");
                    } else {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:cobblestone", "");
                    }
                }
            }
        }

        // A two-block oak door in the west wall.
        addBlock(blocks, palette, paletteIds, 1, 1, 3,
            "minecraft:wooden_door",
            "facing=west,half=lower,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, 1, 2, 3,
            "minecraft:wooden_door",
            "facing=west,half=upper,hinge=left,open=false,powered=false");

        // Stepped roof: broad stair eaves, then two smaller raised tiers.
        addRoofRing(blocks, palette, paletteIds, 0, 6,
            "minecraft:planks", "variant=oak");
        addRoofStairs(blocks, palette, paletteIds, 4, 4, 0, 6);
        addRoofStairs(blocks, palette, paletteIds, 5, 5, 1, 5);
        addRoofStairs(blocks, palette, paletteIds, 6, 6, 2, 4);
        addBlock(blocks, palette, paletteIds, 3, 6, 3,
            "minecraft:planks", "variant=oak");

        rootTag.setTag("palette", palette);
        rootTag.setTag("blocks", blocks);
        rootTag.setTag("entities", new NBTTagList());

        Template template = new Template();
        template.read(rootTag);
        return template;
    }

    private static void addRoofRing(NBTTagList blocks, NBTTagList palette,
                                    Map<String, Integer> paletteIds, int min,
                                    int max, String name, String properties) {
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) {
                if (x == min || x == max || z == min || z == max) {
                    addBlock(blocks, palette, paletteIds, x, 4, z, name, properties);
                }
            }
        }
        for (int x = 1; x <= 5; x++) {
            for (int z = 1; z <= 5; z++) {
                if (x != 1 && x != 5 && z != 1 && z != 5) {
                    addBlock(blocks, palette, paletteIds, x, 4, z, name, properties);
                }
            }
        }
    }

    private static void addRoofStairs(NBTTagList blocks, NBTTagList palette,
                                      Map<String, Integer> paletteIds, int y,
                                      int inset, int min, int max) {
        for (int x = min; x <= max; x++) {
            for (int z = min; z <= max; z++) {
                if (x != min && x != max && z != min && z != max) {
                    continue;
                }
                String facing;
                if (z == min) {
                    facing = "north";
                } else if (z == max) {
                    facing = "south";
                } else if (x == min) {
                    facing = "west";
                } else {
                    facing = "east";
                }
                addBlock(blocks, palette, paletteIds, x, y, z,
                    "minecraft:oak_stairs",
                    "facing=" + facing + ",half=bottom,shape=straight");
            }
        }
    }

    private static void addBlock(NBTTagList blocks, NBTTagList palette,
                                 Map<String, Integer> paletteIds, int x, int y,
                                 int z, String name, String propertyText) {
        String key = name + "|" + propertyText;
        Integer stateId = paletteIds.get(key);
        if (stateId == null) {
            stateId = palette.tagCount();
            NBTTagCompound state = new NBTTagCompound();
            state.setTag("Name", new NBTTagString(name));
            if (!propertyText.isEmpty()) {
                NBTTagCompound properties = new NBTTagCompound();
                String[] entries = propertyText.split(",");
                for (String entry : entries) {
                    String[] pair = entry.split("=", 2);
                    properties.setString(pair[0], pair[1]);
                }
                state.setTag("Properties", properties);
            }
            palette.appendTag(state);
            paletteIds.put(key, stateId);
        }

        NBTTagCompound block = new NBTTagCompound();
        block.setTag("pos", new NBTTagIntArray(new int[] {x, y, z}));
        block.setTag("state", new NBTTagInt(stateId));
        blocks.appendTag(block);
    }
}
