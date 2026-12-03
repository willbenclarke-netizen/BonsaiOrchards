package com.bonsaiorchards;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BonsaiOrchardsMod implements ModInitializer {
    public static final String MOD_ID = "bonsai_orchards";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /**
     * The 16 tree types in tier order. Oak is the base tier and uses the VANILLA oak sapling;
     * every later tier's sapling is crafted from the previous tier's sapling plus 8 of its own acorns.
     * (The recipes themselves are JSON files under data/bonsai_orchards/recipe.)
     */
    public static final String[] TREE_TYPES = {
            "oak", "dirt", "gravel", "sand", "clay", "coal", "iron", "gold",
            "redstone", "lapis", "diamond", "emerald", "netherrack", "glowstone", "quartz", "obsidian"
    };
    public static final String[] ITEM_KINDS = {"sapling", "acorn", "resin"};

    public static Block BONSAI_POT;
    public static Item BONSAI_POT_ITEM;
    public static BlockEntityType<BonsaiPotBlockEntity> BONSAI_POT_BE;

    /** Individual sapling references, used by BonsaiPotBlock and BonsaiPotBlockEntity. OAK_SAPLING is vanilla. */
    public static Item OAK_SAPLING, DIRT_SAPLING, GRAVEL_SAPLING, SAND_SAPLING, CLAY_SAPLING, COAL_SAPLING,
            IRON_SAPLING, GOLD_SAPLING, REDSTONE_SAPLING, LAPIS_SAPLING, DIAMOND_SAPLING, EMERALD_SAPLING,
            NETHERRACK_SAPLING, GLOWSTONE_SAPLING, QUARTZ_SAPLING, OBSIDIAN_SAPLING;
    public static final Map<String, Item> SAPLINGS = new HashMap<>();
    /** Resin and acorn item for each tree type; the pot produces one of each per growth cycle. */
    public static final Map<String, Item> RESINS = new HashMap<>();
    public static final Map<String, Item> ACORNS = new HashMap<>();

    /** The acorn that normal oak leaves drop; the starting point for every other acorn. */
    public static Item OAK_ACORN;

    /** Our own items in tab order (does not include the vanilla oak sapling). */
    public static final List<Item> TREE_ITEMS = new ArrayList<>();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Bonsai Orchards");

        // --- Bonsai pot block, its item, and its block entity ---
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id("bonsai_pot"));
        BONSAI_POT = Registry.register(
                BuiltInRegistries.BLOCK,
                id("bonsai_pot"),
                new BonsaiPotBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWER_POT).setId(blockKey)));

        ResourceKey<Item> potItemKey = ResourceKey.create(Registries.ITEM, id("bonsai_pot"));
        BONSAI_POT_ITEM = Registry.register(
                BuiltInRegistries.ITEM,
                id("bonsai_pot"),
                new BlockItem(BONSAI_POT, new Item.Properties().setId(potItemKey).useBlockDescriptionPrefix()));

        BONSAI_POT_BE = Registry.register(
                BuiltInRegistries.BLOCK_ENTITY_TYPE,
                id("bonsai_pot_be"),
                FabricBlockEntityTypeBuilder.create(BonsaiPotBlockEntity::new, BONSAI_POT).build());

        // --- 16 tree types x (sapling, acorn, resin) ---
        for (String type : TREE_TYPES) {
            for (String kind : ITEM_KINDS) {
                // Oak uses the vanilla sapling, so we register no oak sapling item of our own.
                if (type.equals("oak") && kind.equals("sapling")) {
                    SAPLINGS.put(type, Items.OAK_SAPLING);
                    continue;
                }
                Item item = registerSimpleItem(type + "_" + kind);
                TREE_ITEMS.add(item);
                if (kind.equals("sapling")) {
                    SAPLINGS.put(type, item);
                } else if (kind.equals("acorn")) {
                    ACORNS.put(type, item);
                    if (type.equals("oak")) {
                        OAK_ACORN = item;
                    }
                } else if (kind.equals("resin")) {
                    RESINS.put(type, item);
                }
            }
        }
        OAK_SAPLING = SAPLINGS.get("oak");
        DIRT_SAPLING = SAPLINGS.get("dirt");
        GRAVEL_SAPLING = SAPLINGS.get("gravel");
        SAND_SAPLING = SAPLINGS.get("sand");
        CLAY_SAPLING = SAPLINGS.get("clay");
        COAL_SAPLING = SAPLINGS.get("coal");
        IRON_SAPLING = SAPLINGS.get("iron");
        GOLD_SAPLING = SAPLINGS.get("gold");
        REDSTONE_SAPLING = SAPLINGS.get("redstone");
        LAPIS_SAPLING = SAPLINGS.get("lapis");
        DIAMOND_SAPLING = SAPLINGS.get("diamond");
        EMERALD_SAPLING = SAPLINGS.get("emerald");
        NETHERRACK_SAPLING = SAPLINGS.get("netherrack");
        GLOWSTONE_SAPLING = SAPLINGS.get("glowstone");
        QUARTZ_SAPLING = SAPLINGS.get("quartz");
        OBSIDIAN_SAPLING = SAPLINGS.get("obsidian");

        // --- Normal oak leaves can drop oak acorns ---
        BonsaiOrchardsLoot.register();

        // --- Creative tab ---
        CreativeModeTab tab = FabricCreativeModeTab.builder()
                .icon(() -> new ItemStack(BONSAI_POT_ITEM))
                .title(Component.translatable("itemGroup." + MOD_ID + ".main"))
                .displayItems((context, entries) -> {
                    entries.accept(BONSAI_POT_ITEM);
                    for (Item item : TREE_ITEMS) {
                        entries.accept(item);
                    }
                })
                .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), tab);

        LOGGER.info("Bonsai Orchards registered: 1 block, {} items, 1 creative tab", TREE_ITEMS.size() + 1);
    }

    private static Item registerSimpleItem(String name) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, id(name), new Item(new Item.Properties().setId(key)));
    }
}
