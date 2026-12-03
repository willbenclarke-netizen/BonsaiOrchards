package com.bonsaiorchards.jei;

import com.bonsaiorchards.BonsaiDrops;
import net.minecraft.world.item.Item;

import java.util.List;

/** Display-only entry for JEI: one tree, its cycle length, and what it can drop. */
public record BonsaiDropsRecipe(String type, Item sapling, int cycleTicks, List<BonsaiDrops.DropEntry> drops) {
}
