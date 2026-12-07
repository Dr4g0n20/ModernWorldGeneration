package com.topeagleservers.modernworldgeneration.world;

import net.minecraft.init.Items;
import net.minecraft.world.storage.loot.LootEntry;
import net.minecraft.world.storage.loot.LootPool;
import net.minecraft.world.storage.loot.LootTable;
import net.minecraft.world.storage.loot.RandomValueRange;
import net.minecraft.world.storage.loot.functions.LootFunction;
import net.minecraft.world.storage.loot.conditions.LootCondition;
import net.minecraft.world.storage.loot.LootEntryItem;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.LootTableLoadEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Adds a small bonus reward pool to structure chest loot tables.
 * This uses vanilla items and leaves each structure's original loot intact.
 */
public class StructureLootHandler {
    private static final String BONUS_POOL = "modernworldgeneration_structure_bonus";

    @SubscribeEvent
    public void onLootTableLoad(LootTableLoadEvent event) {
        ResourceLocation name = event.getName();
        String path = name.getPath();

        // Vanilla and modded structure chest tables conventionally live here.
        // The bonus starter chest is intentionally excluded.
        if (!path.startsWith("chests/") || "chests/spawn_bonus_chest".equals(path)) {
            return;
        }

        LootEntry[] rewards = new LootEntry[] {
            entry(Items.IRON_INGOT, 12, "bonus_iron"),
            entry(Items.GOLD_INGOT, 9, "bonus_gold"),
            entry(Items.GOLDEN_CARROT, 8, "bonus_golden_carrot"),
            entry(Items.ENDER_PEARL, 7, "bonus_ender_pearl"),
            entry(Items.EXPERIENCE_BOTTLE, 7, "bonus_experience"),
            entry(Items.SADDLE, 5, "bonus_saddle"),
            entry(Items.NAME_TAG, 5, "bonus_name_tag"),
            entry(Items.GOLDEN_APPLE, 4, "bonus_golden_apple"),
            entry(Items.EMERALD, 4, "bonus_emerald"),
            entry(Items.DIAMOND, 3, "bonus_diamond")
        };

        LootPool bonusPool = new LootPool(
            rewards,
            new LootCondition[0],
            new RandomValueRange(1.0F, 2.0F),
            new RandomValueRange(0.0F),
            BONUS_POOL
        );
        event.getTable().addPool(bonusPool);
    }

    private static LootEntryItem entry(net.minecraft.item.Item item, int weight, String name) {
        return new LootEntryItem(
            item,
            weight,
            0,
            new LootFunction[0],
            new LootCondition[0],
            name
        );
    }
}
