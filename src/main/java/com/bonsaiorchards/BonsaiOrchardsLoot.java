package com.bonsaiorchards;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Adds a small chance for normal oak leaves to drop an oak acorn, without replacing vanilla's loot table
 * (so it stacks cleanly with other mods that also touch oak leaves).
 *
 * If this class ever causes trouble, deleting it and the BonsaiOrchardsLoot.register() call in
 * BonsaiOrchardsMod is safe: nothing else depends on it (oak acorns can still be obtained via /give).
 */
public final class BonsaiOrchardsLoot {
    /** Chance per leaf broken or decayed. 0.10 = 1 in 10. Tweak freely. */
    public static final float OAK_ACORN_LEAF_CHANCE = 0.10f;

    private BonsaiOrchardsLoot() {}

    public static void register() {
        ResourceKey<LootTable> oakLeaves = ResourceKey.create(
                Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("minecraft", "blocks/oak_leaves"));

        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            if (key.equals(oakLeaves)) {
                tableBuilder.withPool(LootPool.lootPool()
                        .when(LootItemRandomChanceCondition.randomChance(OAK_ACORN_LEAF_CHANCE))
                        .add(LootItem.lootTableItem(BonsaiOrchardsMod.OAK_ACORN)));
            }
        });
    }
}
