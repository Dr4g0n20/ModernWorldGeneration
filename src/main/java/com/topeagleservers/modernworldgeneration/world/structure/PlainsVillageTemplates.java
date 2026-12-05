package com.topeagleservers.modernworldgeneration.world.structure;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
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
        String[] required = {
            "houses/plains_small_house_1",
            "houses/plains_small_house_2",
            "houses/plains_small_house_3",
            "houses/plains_small_house_4",
            "houses/plains_library_1",
            "houses/plains_armorer_house_1"
        };
        for (String name : required) {
            if (get(name) != null) {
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
}
