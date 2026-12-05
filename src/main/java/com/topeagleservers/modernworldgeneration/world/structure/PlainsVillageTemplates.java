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
            if (relativeName.matches("houses/plains_small_house_[1-8]")) {
                int number = Integer.parseInt(relativeName.substring(relativeName.lastIndexOf('_') + 1));
                Template starter = number == 1 ? createStarterHouse() : createHouseVariant(number);
                CACHE.put(relativeName, starter);
                return starter;
            }
            if (relativeName.equals("houses/plains_medium_house_1")) {
                Template house = createLargeHouse(1);
                CACHE.put(relativeName, house);
                return house;
            }
            if (relativeName.equals("houses/plains_medium_house_2")) {
                Template house = createLargeHouse(2);
                CACHE.put(relativeName, house);
                return house;
            }
            if (relativeName.equals("houses/plains_big_house_1")) {
                Template house = createLargeHouse(3);
                CACHE.put(relativeName, house);
                return house;
            }
            if (isSpecializedBuilding(relativeName)) {
                Template building = createSpecializedBuilding(relativeName);
                CACHE.put(relativeName, building);
                return building;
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

    private static boolean isSpecializedBuilding(String name) {
        return name.matches("houses/plains_(library_1|armorer_house_1|tool_smith_1|butcher_shop_1|large_farm_1|animal_pen_3|cartographer_house_1|cleric_house_1|fisherman_house_1|fletcher_house_1|shepherd_house_1|weaponsmith_house_1|leatherworker_house_1|mason_house_1)");
    }

    /**
     * Hand-built 1.12.2 profession and work-area buildings. These are original
     * adaptations using blocks available in 1.12.2, not copied modern assets.
     */
    private static Template createSpecializedBuilding(String name) {
        String id = name.substring("houses/plains_".length());
        String wallBlock = "minecraft:stained_hardened_clay";
        String wallProperties = "color=white";
        String workstation = "minecraft:crafting_table";
        String workstationProperties = "";
        boolean outdoorWorkArea = false;

        if (id.startsWith("library")) {
            wallProperties = "color=light_blue";
            workstation = "minecraft:bookshelf";
        } else if (id.startsWith("armorer")) {
            wallProperties = "color=gray";
            workstation = "minecraft:anvil";
            workstationProperties = "damage=0,facing=north";
        } else if (id.startsWith("tool_smith")) {
            wallProperties = "color=silver";
            workstation = "minecraft:crafting_table";
        } else if (id.startsWith("butcher")) {
            wallProperties = "color=red";
            workstation = "minecraft:cauldron";
            workstationProperties = "level=0";
        } else if (id.startsWith("cartographer")) {
            wallProperties = "color=blue";
            workstation = "minecraft:crafting_table";
        } else if (id.startsWith("cleric")) {
            wallProperties = "color=purple";
            workstation = "minecraft:brewing_stand";
        } else if (id.startsWith("fisherman")) {
            wallProperties = "color=cyan";
            workstation = "minecraft:cauldron";
            workstationProperties = "level=3";
        } else if (id.startsWith("fletcher")) {
            wallProperties = "color=lime";
            workstation = "minecraft:crafting_table";
        } else if (id.startsWith("shepherd")) {
            wallProperties = "color=yellow";
            workstation = "minecraft:wool";
            workstationProperties = "color=white";
        } else if (id.startsWith("weaponsmith")) {
            wallProperties = "color=black";
            workstation = "minecraft:anvil";
            workstationProperties = "damage=0,facing=north";
        } else if (id.startsWith("leatherworker")) {
            wallProperties = "color=brown";
            workstation = "minecraft:cauldron";
            workstationProperties = "level=0";
        } else if (id.startsWith("mason")) {
            wallBlock = "minecraft:stonebrick";
            wallProperties = "";
            workstation = "minecraft:furnace";
            workstationProperties = "facing=north,lit=false";
        } else if (id.startsWith("large_farm")) {
            wallProperties = "color=green";
            outdoorWorkArea = true;
        } else if (id.startsWith("animal_pen")) {
            wallProperties = "color=orange";
            outdoorWorkArea = true;
        }

        int width = 9;
        int depth = 9;
        NBTTagCompound rootTag = new NBTTagCompound();
        rootTag.setTag("size", new NBTTagIntArray(new int[] {width, 8, depth}));
        NBTTagList palette = new NBTTagList();
        NBTTagList blocks = new NBTTagList();
        Map<String, Integer> paletteIds = new HashMap<String, Integer>();

        // Foundation and timber-framed walls.
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                addBlock(blocks, palette, paletteIds, x, 0, z,
                    "minecraft:planks", "variant=oak");
            }
        }
        for (int y = 1; y <= 3; y++) {
            for (int x = 1; x <= 7; x++) {
                for (int z = 1; z <= 7; z++) {
                    boolean edge = x == 1 || x == 7 || z == 1 || z == 7;
                    if (!edge) continue;
                    boolean corner = (x == 1 || x == 7) && (z == 1 || z == 7);
                    if (corner) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:log", "axis=y,variant=oak");
                    } else if (z == 1 && x == 4 && y <= 2) {
                        // Leave the front doorway open.
                    } else if (y == 2 && ((x == 4 && z == 7) || (z == 4 && x == 7))) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:glass_pane", "");
                    } else {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            wallBlock, wallProperties);
                    }
                }
            }
        }
        addBlock(blocks, palette, paletteIds, 4, 1, 1, "minecraft:wooden_door",
            "facing=south,half=lower,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, 4, 2, 1, "minecraft:wooden_door",
            "facing=south,half=upper,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, 4, 0, 0, "minecraft:wooden_stairs",
            "facing=south,half=bottom,shape=straight");

        // Roof eaves and raised central ridge.
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                if (x == 0 || x == 8 || z == 0 || z == 8) {
                    String facing = z == 0 ? "north" : (z == 8 ? "south" : (x == 0 ? "west" : "east"));
                    addBlock(blocks, palette, paletteIds, x, 4, z,
                        "minecraft:wooden_stairs",
                        "facing=" + facing + ",half=bottom,shape=straight");
                } else if (x >= 2 && x <= 6 && z >= 2 && z <= 6) {
                    addBlock(blocks, palette, paletteIds, x, 4, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                addBlock(blocks, palette, paletteIds, x, 5, z,
                    "minecraft:planks", "variant=oak");
            }
        }

        if (id.startsWith("large_farm")) {
            // A compact irrigated crop plot attached to the farmhouse.
            for (int x = 0; x <= 2; x++) {
                for (int z = 3; z <= 7; z++) {
                    addBlock(blocks, palette, paletteIds, x, 0, z,
                        "minecraft:farmland", "moisture=7");
                    addBlock(blocks, palette, paletteIds, x, 1, z,
                        "minecraft:wheat", "age=7");
                }
            }
            addBlock(blocks, palette, paletteIds, 1, 0, 2, "minecraft:water", "level=0");
        } else if (id.startsWith("animal_pen")) {
            for (int x = 0; x <= 8; x++) {
                for (int z = 0; z <= 8; z++) {
                    if (x == 0 || x == 8 || z == 0 || z == 8) {
                        addBlock(blocks, palette, paletteIds, x, 0, z,
                            "minecraft:fence", "");
                    }
                }
            }
            addBlock(blocks, palette, paletteIds, 4, 0, 0,
                "minecraft:fence_gate", "facing=south,open=false,powered=false");
        } else {
            addBlock(blocks, palette, paletteIds, 4, 1, 4,
                workstation, workstationProperties);
            addBlock(blocks, palette, paletteIds, 5, 1, 4,
                "minecraft:crafting_table", "");
            if (id.startsWith("cleric")) {
                addBlock(blocks, palette, paletteIds, 3, 1, 4,
                    "minecraft:nether_wart", "age=3");
            }
        }

        rootTag.setTag("palette", palette);
        rootTag.setTag("blocks", blocks);
        rootTag.setTag("entities", new NBTTagList());
        Template template = new Template();
        template.read(rootTag);
        return template;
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
            "minecraft:wooden_stairs", "facing=east,half=bottom,shape=straight");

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

    /**
     * Native 1.12.2 adaptations of the other modern plains small-house
     * designs. Their silhouettes and distinguishing features are preserved
     * where possible; newer-only blocks are substituted with 1.12.2 blocks.
     */
    private static Template createHouseVariant(int variant) {
        NBTTagCompound rootTag = new NBTTagCompound();
        int width = variant == 5 ? 9 : 7;
        int depth = variant == 5 ? 9 : 7;
        int height = variant == 5 ? 10 : 8;
        rootTag.setTag("size", new NBTTagIntArray(new int[] {width, height, depth}));

        NBTTagList palette = new NBTTagList();
        NBTTagList blocks = new NBTTagList();
        Map<String, Integer> paletteIds = new HashMap<String, Integer>();

        String wallName = variant == 2 ? "minecraft:stained_hardened_clay" : "minecraft:cobblestone";
        String wallProperties = variant == 2 ? "color=white" : "";
        String roofName = variant == 2 || variant == 7 ? "minecraft:planks" : "minecraft:wooden_stairs";
        String roofProperties = roofName.endsWith("planks") ? "variant=oak" : "facing=north,half=bottom,shape=straight";

        // Foundation and timber frame.
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < depth - 1; z++) {
                addBlock(blocks, palette, paletteIds, x, 0, z,
                    "minecraft:planks", "variant=oak");
            }
        }
        for (int x : new int[] {1, width - 2}) {
            for (int z : new int[] {1, depth - 2}) {
                for (int y = 0; y <= (variant == 5 ? 6 : 3); y++) {
                    addBlock(blocks, palette, paletteIds, x, y, z,
                        "minecraft:log", "axis=y,variant=oak");
                }
            }
        }

        int wallTop = variant == 5 ? 6 : 3;
        for (int y = 1; y <= wallTop; y++) {
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < depth - 1; z++) {
                    boolean edge = x == 1 || x == width - 2 || z == 1 || z == depth - 2;
                    if (!edge || ((x == 1 || x == width - 2) && (z == 1 || z == depth - 2))) {
                        continue;
                    }
                    boolean doorway = x == 1 && z == depth / 2 && y <= 2;
                    if (doorway) continue;

                    boolean window = y == 2 && ((x == 1 && z == 2)
                        || (x == width - 2 && z == depth / 2)
                        || (z == depth - 2 && x == width / 2));
                    if (window) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:glass_pane", "");
                    } else {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            wallName, wallProperties);
                    }
                }
            }
        }

        // Door, entrance step, and interior light.
        addBlock(blocks, palette, paletteIds, 1, 1, depth / 2,
            "minecraft:wooden_door",
            "facing=west,half=lower,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, 1, 2, depth / 2,
            "minecraft:wooden_door",
            "facing=west,half=upper,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, 0, 0, depth / 2,
            "minecraft:wooden_stairs", "facing=east,half=bottom,shape=straight");
        addBlock(blocks, palette, paletteIds, width - 3, 3, depth - 3,
            "minecraft:torch", "");

        // Roof: stepped plank roof for house 2/7, stair roof for the others.
        if (roofName.endsWith("planks")) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    addBlock(blocks, palette, paletteIds, x, wallTop + 1, z,
                        roofName, roofProperties);
                }
            }
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < depth - 1; z++) {
                    addBlock(blocks, palette, paletteIds, x, wallTop + 2, z,
                        roofName, roofProperties);
                }
            }
        } else {
            int roofY = wallTop + 1;
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < depth; z++) {
                    if (x == 0 || x == width - 1 || z == 0 || z == depth - 1) {
                        addBlock(blocks, palette, paletteIds, x, roofY, z,
                            "minecraft:wooden_stairs",
                            "facing=north,half=bottom,shape=straight");
                    }
                }
            }
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < depth - 1; z++) {
                    addBlock(blocks, palette, paletteIds, x, roofY, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }

        // Distinctive details based on each official house description.
        if (variant == 4) {
            addBlock(blocks, palette, paletteIds, 3, 1, 3,
                "minecraft:stone_stairs", "facing=north,half=bottom,shape=straight");
        } else if (variant == 5) {
            // Upper floor and a small balcony with fence railing.
            for (int x = 2; x <= 6; x++) {
                for (int z = 2; z <= 6; z++) {
                    addBlock(blocks, palette, paletteIds, x, 4, z,
                        "minecraft:planks", "variant=oak");
                }
            }
            for (int x = 3; x <= 5; x++) {
                addBlock(blocks, palette, paletteIds, x, 4, 0,
                    "minecraft:planks", "variant=oak");
                addBlock(blocks, palette, paletteIds, x, 5, 0,
                    "minecraft:fence", "");
            }
            addBlock(blocks, palette, paletteIds, 7, 5, 4,
                "minecraft:wooden_door",
                "facing=east,half=lower,hinge=left,open=false,powered=false");
        } else if (variant == 6) {
            for (int x : new int[] {1, 5}) {
                for (int z : new int[] {0, 1}) {
                    addBlock(blocks, palette, paletteIds, x, 0, z,
                        "minecraft:dirt", "");
                    addBlock(blocks, palette, paletteIds, x, 1, z,
                        "minecraft:yellow_flower", "type=dandelion");
                }
            }
        } else if (variant == 7) {
            addBlock(blocks, palette, paletteIds, 4, 1, 4,
                "minecraft:chest", "facing=north");
        } else if (variant == 8) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (Math.abs(x) + Math.abs(z) > 1) continue;
                    int farmX = 3 + x * 3;
                    int farmZ = 3 + z * 3;
                    addBlock(blocks, palette, paletteIds, farmX, 0, farmZ,
                        "minecraft:farmland", "moisture=7");
                    addBlock(blocks, palette, paletteIds, farmX, 1, farmZ,
                        "minecraft:wheat", "age=7");
                }
            }
        }

        rootTag.setTag("palette", palette);
        rootTag.setTag("blocks", blocks);
        rootTag.setTag("entities", new NBTTagList());
        Template template = new Template();
        template.read(rootTag);
        return template;
    }

    /**
     * 1.12.2-compatible residential adaptations of the three larger
     * plains-village house templates: two medium houses and the big house.
     * These are hand-built equivalents, not copied official structure files.
     */
    private static Template createLargeHouse(int variant) {
        int width = variant == 1 ? 11 : 13;
        int depth = variant == 3 ? 13 : 9;
        int height = variant == 3 ? 12 : 8;
        int groundWallTop = variant == 3 ? 4 : 4;

        NBTTagCompound rootTag = new NBTTagCompound();
        rootTag.setTag("size", new NBTTagIntArray(new int[] {width, height, depth}));
        NBTTagList palette = new NBTTagList();
        NBTTagList blocks = new NBTTagList();
        Map<String, Integer> paletteIds = new HashMap<String, Integer>();

        // Broad stone foundation and oak floor.
        for (int x = 1; x < width - 1; x++) {
            for (int z = 1; z < depth - 1; z++) {
                addBlock(blocks, palette, paletteIds, x, 0, z,
                    "minecraft:planks", "variant=oak");
            }
        }

        // The big house has a second complete floor; medium house 2 has
        // two joined wings with separate entrances.
        if (variant == 3) {
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < depth - 1; z++) {
                    addBlock(blocks, palette, paletteIds, x, 5, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }

        for (int y = 1; y <= groundWallTop; y++) {
            for (int x = 1; x < width - 1; x++) {
                for (int z = 1; z < depth - 1; z++) {
                    boolean edge = x == 1 || x == width - 2 || z == 1 || z == depth - 2;
                    if (!edge) continue;
                    boolean corner = (x == 1 || x == width - 2)
                        && (z == 1 || z == depth - 2);
                    if (corner) {
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            "minecraft:log", "axis=y,variant=oak");
                    } else {
                        boolean doorway = z == 1 && (x == width / 2
                            || (variant == 2 && x == width / 2 - 2)) && y <= 2;
                        boolean window = y == 2 && ((z == depth - 2 && x % 3 == 0)
                            || (x == width - 2 && z == depth / 2));
                        if (doorway) continue;
                        addBlock(blocks, palette, paletteIds, x, y, z,
                            window ? "minecraft:glass_pane" : "minecraft:cobblestone", "");
                    }
                }
            }
        }

        // Add an internal dividing wall to the joined-house design.
        if (variant == 2) {
            for (int y = 1; y <= groundWallTop; y++) {
                for (int z = 2; z < depth - 2; z++) {
                    addBlock(blocks, palette, paletteIds, width / 2, y, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }

        // Second storey of the big house, with generous windows.
        if (variant == 3) {
            for (int y = 6; y <= 8; y++) {
                for (int x = 1; x < width - 1; x++) {
                    for (int z = 1; z < depth - 1; z++) {
                        boolean edge = x == 1 || x == width - 2 || z == 1 || z == depth - 2;
                        if (!edge) continue;
                        boolean corner = (x == 1 || x == width - 2)
                            && (z == 1 || z == depth - 2);
                        if (corner) {
                            addBlock(blocks, palette, paletteIds, x, y, z,
                                "minecraft:log", "axis=y,variant=oak");
                        } else if (y == 7 && (x == width / 2 || z == depth / 2)) {
                            addBlock(blocks, palette, paletteIds, x, y, z,
                                "minecraft:glass_pane", "");
                        } else {
                            addBlock(blocks, palette, paletteIds, x, y, z,
                                "minecraft:planks", "variant=oak");
                        }
                    }
                }
            }
            // Balcony along the front of the upper floor.
            for (int x = 4; x <= 8; x++) {
                addBlock(blocks, palette, paletteIds, x, 5, 0,
                    "minecraft:planks", "variant=oak");
                addBlock(blocks, palette, paletteIds, x, 6, 0,
                    "minecraft:fence", "");
            }
        }

        // Entrance doors and steps.
        int doorX = width / 2;
        addBlock(blocks, palette, paletteIds, doorX, 1, 1,
            "minecraft:wooden_door",
            "facing=south,half=lower,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, doorX, 2, 1,
            "minecraft:wooden_door",
            "facing=south,half=upper,hinge=left,open=false,powered=false");
        addBlock(blocks, palette, paletteIds, doorX, 0, 0,
            "minecraft:wooden_stairs", "facing=north,half=bottom,shape=straight");
        if (variant == 2) {
            int secondDoorX = width / 2 - 2;
            addBlock(blocks, palette, paletteIds, secondDoorX, 1, 1,
                "minecraft:wooden_door",
                "facing=south,half=lower,hinge=left,open=false,powered=false");
            addBlock(blocks, palette, paletteIds, secondDoorX, 2, 1,
                "minecraft:wooden_door",
                "facing=south,half=upper,hinge=left,open=false,powered=false");
        }

        // A layered oak roof gives the houses a recognisably larger silhouette.
        int roofY = variant == 3 ? 9 : 5;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                boolean edge = x == 0 || x == width - 1 || z == 0 || z == depth - 1;
                if (edge) {
                    addBlock(blocks, palette, paletteIds, x, roofY, z,
                        "minecraft:wooden_stairs",
                        "facing=north,half=bottom,shape=straight");
                } else {
                    addBlock(blocks, palette, paletteIds, x, roofY, z,
                        "minecraft:planks", "variant=oak");
                }
            }
        }
        for (int x = 2; x < width - 2; x++) {
            for (int z = 2; z < depth - 2; z++) {
                addBlock(blocks, palette, paletteIds, x, roofY + 1, z,
                    "minecraft:planks", "variant=oak");
            }
        }

        // Interior lighting and furnishings.
        addBlock(blocks, palette, paletteIds, 2, 2, depth - 2,
            "minecraft:torch", "");
        addBlock(blocks, palette, paletteIds, width - 3, 2, depth - 2,
            "minecraft:torch", "");
        addBlock(blocks, palette, paletteIds, width - 3, 1, depth - 3,
            "minecraft:chest", "facing=north");
        if (variant == 3) {
            addBlock(blocks, palette, paletteIds, 2, 7, depth - 2,
                "minecraft:torch", "");
            addBlock(blocks, palette, paletteIds, width - 3, 7, depth - 2,
                "minecraft:torch", "");
            addBlock(blocks, palette, paletteIds, width - 3, 6, depth - 3,
                "minecraft:chest", "facing=north");
        }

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
                    "minecraft:wooden_stairs",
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
