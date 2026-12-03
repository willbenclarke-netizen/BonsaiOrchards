package com.bonsaiorchards.client;

import com.bonsaiorchards.BonsaiOrchardsMod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Adds short help lines to the mod's items. */
public class BonsaiTooltips implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!id.getNamespace().equals(BonsaiOrchardsMod.MOD_ID)) {
                return;
            }
            String path = id.getPath();
            String text = null;
            if (path.equals("bonsai_pot")) {
                text = "Right-click with a soil, then a sapling.";
            } else if (path.endsWith("_sapling")) {
                text = "Plant it in a Bonsai Pot on a soil it likes.";
            } else if (path.endsWith("_acorn")) {
                text = "Craft with resin to make this tier's resource.";
            } else if (path.endsWith("_resin")) {
                text = "Craft with acorns to make this tier's resource.";
            }
            if (text != null) {
                lines.add(Component.literal(text).withStyle(ChatFormatting.GRAY));
            }
        });
    }
}
