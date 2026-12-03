package com.bonsaiorchards.jei;

import com.bonsaiorchards.BonsaiDrops;
import com.bonsaiorchards.BonsaiOrchardsMod;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;

/** Registers the Bonsai Pot drops category with JEI. Only JEI loads this class. */
public class BonsaiJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return BonsaiOrchardsMod.id("jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new BonsaiDropsCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<BonsaiDropsRecipe> recipes = new ArrayList<>();
        for (String type : BonsaiDrops.allTypes()) {
            Item sapling = BonsaiDrops.saplingFor(type);
            if (sapling == null) {
                continue;
            }
            recipes.add(new BonsaiDropsRecipe(type, sapling, BonsaiDrops.cycleTime(type), BonsaiDrops.getDrops(type)));
        }
        registration.addRecipes(BonsaiDropsCategory.TYPE, recipes);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(BonsaiDropsCategory.TYPE, BonsaiOrchardsMod.BONSAI_POT_ITEM);
    }
}
