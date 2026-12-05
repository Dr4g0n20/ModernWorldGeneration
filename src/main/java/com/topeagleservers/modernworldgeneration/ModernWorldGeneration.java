package com.topeagleservers.modernworldgeneration;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.common.MinecraftForge;
import java.io.File;
import com.topeagleservers.modernworldgeneration.world.structure.PlainsTownGenerator;
import com.topeagleservers.modernworldgeneration.world.structure.PlainsVillageTemplates;
import com.topeagleservers.modernworldgeneration.world.ModernWorldType;
import com.topeagleservers.modernworldgeneration.world.VillageLifeHandler;
import com.topeagleservers.modernworldgeneration.world.SlimeChunkSpawnHandler;
import com.topeagleservers.modernworldgeneration.command.CommandLocateTown;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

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
        // Loading this class registers the custom world type with Minecraft.
        ModernWorldType.INSTANCE.getName();
        PlainsVillageTemplates.configure(new File(event.getModConfigurationDirectory(), "modernworldgeneration/village_templates"));
        GameRegistry.registerWorldGenerator(new PlainsTownGenerator(), 20);
        MinecraftForge.EVENT_BUS.register(new VillageLifeHandler());
        MinecraftForge.EVENT_BUS.register(new SlimeChunkSpawnHandler());
    }
    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandLocateTown());
    }

}
