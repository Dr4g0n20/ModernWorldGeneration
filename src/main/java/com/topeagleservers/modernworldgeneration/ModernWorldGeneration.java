package com.topeagleservers.modernworldgeneration;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.config.Configuration;
import java.io.File;
import com.topeagleservers.modernworldgeneration.world.structure.PlainsTownGenerator;
import com.topeagleservers.modernworldgeneration.world.structure.PlainsVillageTemplates;
import com.topeagleservers.modernworldgeneration.world.ModernWorldType;
import com.topeagleservers.modernworldgeneration.world.VillageLifeHandler;
import com.topeagleservers.modernworldgeneration.world.SlimeChunkSpawnHandler;
import com.topeagleservers.modernworldgeneration.world.MobSpawnCapHandler;
import com.topeagleservers.modernworldgeneration.world.MobSpawnGroupHandler;
import com.topeagleservers.modernworldgeneration.world.StructureLootHandler;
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
        MinecraftForge.EVENT_BUS.register(new StructureLootHandler());

        // Independent natural-spawn caps for each mob class around each player.
        Configuration config = new Configuration(
            new File(event.getModConfigurationDirectory(), "modernworldgeneration.cfg"));
        config.load();
        int hostileCap = config.getInt("hostileCapPerMobType", "mob-spawning",
            12, 0, 1000, "Natural hostile mobs allowed per mob type around each player.");
        int passiveCap = config.getInt("passiveCapPerMobType", "mob-spawning",
            12, 0, 1000, "Natural passive/neutral mobs allowed per mob type around each player.");
        int radius = config.getInt("playerSpawnRadius", "mob-spawning",
            128, 16, 256, "Horizontal and vertical radius used to count mobs around a player.");
        if (config.hasChanged()) {
            config.save();
        }
        MobSpawnCapHandler.configure(hostileCap, passiveCap, radius);
        MinecraftForge.EVENT_BUS.register(new MobSpawnCapHandler());
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // Vanilla biome spawn lists define natural pack sizes.
        MobSpawnGroupHandler.applyGroupSizes();
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandLocateTown());
    }
}
