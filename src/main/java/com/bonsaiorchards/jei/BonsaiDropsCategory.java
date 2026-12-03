package com.bonsaiorchards.jei;

import com.bonsaiorchards.BonsaiDrops;
import com.bonsaiorchards.BonsaiOrchardsMod;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** JEI category showing what a sapling drops in the Bonsai Pot, with chances and amounts. */
public class BonsaiDropsCategory extends AbstractRecipeCategory<BonsaiDropsRecipe> {
    public static final IRecipeType<BonsaiDropsRecipe> TYPE =
            IRecipeType.create(BonsaiOrchardsMod.MOD_ID, "bonsai_drops", BonsaiDropsRecipe.class);

    private static final int SLOT = 18;
    private static final int COLUMNS = 5;
    private static final int ROWS = 2;
    private static final int HEIGHT = ROWS * SLOT + 8;

    public BonsaiDropsCategory(IGuiHelper helper) {
        super(TYPE,
                Component.literal("Bonsai Pot"),
                helper.createDrawableItemLike(BonsaiOrchardsMod.BONSAI_POT_ITEM),
                4 + SLOT + 2 + SLOT + 10 + COLUMNS * SLOT + 4,
                HEIGHT);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BonsaiDropsRecipe recipe, IFocusGroup focuses) {
        int middleY = (HEIGHT - SLOT) / 2;
        String seconds = formatSeconds(recipe.cycleTicks());

        builder.addInputSlot(4, middleY)
                .setStandardSlotBackground()
                .add(new ItemStack(recipe.sapling()))
                .addRichTooltipCallback((slotView, tooltip) ->
                        tooltip.add(Component.literal("One cycle every " + seconds + " s")));

        var soilSlot = builder.addInputSlot(4 + SLOT + 2, middleY).setStandardSlotBackground();
        for (Item soil : BonsaiDrops.acceptedSoils(recipe.type())) {
            soilSlot.add(new ItemStack(soil));
        }
        soilSlot.addRichTooltipCallback((slotView, tooltip) ->
                slotView.getDisplayedItemStack().ifPresent(stack -> {
                    Item soil = stack.getItem();
                    float speed = BonsaiDrops.soilSpeed(soil);
                    float drops = BonsaiDrops.soilDropMultiplier(soil);
                    if (speed > 1.0f) {
                        tooltip.add(Component.literal("Growth: " + Math.round((speed - 1.0f) * 100f) + "% faster"));
                    }
                    if (drops > 1.0f) {
                        tooltip.add(Component.literal("Drop chances: +" + Math.round((drops - 1.0f) * 100f) + "%"));
                    }
                    if (speed <= 1.0f && drops <= 1.0f) {
                        tooltip.add(Component.literal("No bonus"));
                    }
                }));

        int startX = 4 + SLOT + 2 + SLOT + 10;
        List<BonsaiDrops.DropEntry> drops = recipe.drops();
        for (int i = 0; i < drops.size() && i < COLUMNS * ROWS; i++) {
            BonsaiDrops.DropEntry entry = drops.get(i);
            int x = startX + (i % COLUMNS) * SLOT;
            int y = 4 + (i / COLUMNS) * SLOT;
            String chance = Math.round(entry.chance() * 100f) + "% chance";
            String amount = entry.min() == entry.max()
                    ? "Amount: " + entry.min()
                    : "Amount: " + entry.min() + "-" + entry.max();
            builder.addOutputSlot(x, y)
                    .setStandardSlotBackground()
                    .add(new ItemStack(entry.item()))
                    .addRichTooltipCallback((slotView, tooltip) -> {
                        tooltip.add(Component.literal(chance));
                        tooltip.add(Component.literal(amount));
                    });
        }
    }

    private static String formatSeconds(int ticks) {
        double s = ticks / 20.0;
        return s == Math.floor(s) ? String.valueOf((int) s) : String.valueOf(s);
    }
}
