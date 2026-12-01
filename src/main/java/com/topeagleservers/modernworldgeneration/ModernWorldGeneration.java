package com.topeagleservers.modernworldgeneration;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

@Mod(
    modid = ModernWorldGeneration.MODID,
    name = ModernWorldGeneration.NAME,
    version = ModernWorldGeneration.VERSION,
    acceptedMinecraftVersions = "[1.12.2]"
)
public class ModernWorldGeneration {
    public static final String MODID = "modernworldgeneration";
    public static final String NAME = "Modern World Generation";
    public static final String VERSION = "0.1.0";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // The custom world type and generator will be registered here.
    }
}
