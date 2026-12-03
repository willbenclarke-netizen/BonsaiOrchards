package com.bonsaiorchards;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Trees, soils and drop tables, loaded from JSON files in config/bonsai_orchards/ (trees/ and soils/).
 * On first run the folders are filled with defaults, which you can then edit (restart to apply).
 * Delete a folder to get its defaults back. Every DropEntry rolls independently each cycle.
 */
public final class BonsaiDrops {
    public record DropEntry(Item item, float chance, int min, int max) {}

    private record Tree(String id, int order, Item sapling, int cycleTicks, Set<String> soilGroups, List<DropEntry> drops) {}

    private record Soil(Item item, float speed, float dropMultiplier, Set<String> groups) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static final Item[] LOGS = {
            Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.JUNGLE_LOG,
            Items.ACACIA_LOG, Items.DARK_OAK_LOG, Items.CHERRY_LOG
    };

    /** Default vanilla trees, in JEI / pot-visual order (the mineral tiers come first). */
    private static final Map<String, Item> DEFAULT_VANILLA = new LinkedHashMap<>();
    static {
        DEFAULT_VANILLA.put("spruce", Items.SPRUCE_SAPLING);
        DEFAULT_VANILLA.put("birch", Items.BIRCH_SAPLING);
        DEFAULT_VANILLA.put("jungle", Items.JUNGLE_SAPLING);
        DEFAULT_VANILLA.put("acacia", Items.ACACIA_SAPLING);
        DEFAULT_VANILLA.put("dark_oak", Items.DARK_OAK_SAPLING);
        DEFAULT_VANILLA.put("pale_oak", Items.PALE_OAK_SAPLING);
        DEFAULT_VANILLA.put("cherry", Items.CHERRY_SAPLING);
        DEFAULT_VANILLA.put("mangrove", Items.MANGROVE_PROPAGULE);
        DEFAULT_VANILLA.put("azalea", Items.AZALEA);
        DEFAULT_VANILLA.put("flowering_azalea", Items.FLOWERING_AZALEA);
        DEFAULT_VANILLA.put("crimson_fungus", Items.CRIMSON_FUNGUS);
        DEFAULT_VANILLA.put("warped_fungus", Items.WARPED_FUNGUS);
    }

    private static volatile boolean loaded = false;
    private static Map<String, Tree> trees = new LinkedHashMap<>();
    private static Map<Item, Soil> soils = new LinkedHashMap<>();

    private BonsaiDrops() {}

    // ------------------------------------------------------------------ public API

    /** Index used by the pot's "tree" block-state property (0-27). Unknown trees show as 0 (oak look). */
    public static int treeIndex(Item saplingItem) {
        String type = vanillaTypeOf(saplingItem);
        if ("poplar".equals(type)) {
            return 28;
        }
        if (type == null) {
            return 0;
        }
        for (int i = 0; i < BonsaiOrchardsMod.TREE_TYPES.length; i++) {
            if (BonsaiOrchardsMod.TREE_TYPES[i].equals(type)) {
                return i;
            }
        }
        int index = BonsaiOrchardsMod.TREE_TYPES.length;
        for (String name : DEFAULT_VANILLA.keySet()) {
            if (name.equals(type)) {
                return index;
            }
            index++;
        }
        return 0;
    }

    public static boolean isSoil(Item item) {
        ensureLoaded();
        return soils.containsKey(item);
    }

    /** Id of the tree whose sapling is this item (any tree from the files), or null. */
    public static String vanillaTypeOf(Item item) {
        ensureLoaded();
        for (Tree tree : trees.values()) {
            if (tree.sapling() == item) {
                return tree.id();
            }
        }
        return null;
    }

    public static List<String> allTypes() {
        ensureLoaded();
        return new ArrayList<>(trees.keySet());
    }

    public static Item saplingFor(String type) {
        ensureLoaded();
        Tree tree = trees.get(type);
        return tree == null ? null : tree.sapling();
    }

    public static List<Item> soilItems() {
        ensureLoaded();
        return new ArrayList<>(soils.keySet());
    }

    /** Ticks per growth cycle (20 ticks = 1 second), before any soil bonus. */
    public static int cycleTime(String type) {
        ensureLoaded();
        Tree tree = trees.get(type);
        return tree == null ? 200 : tree.cycleTicks();
    }

    /** Cycle length in ticks for this tree on this soil. */
    public static int cycleTime(String type, Item soil) {
        return Math.max(1, Math.round(cycleTime(type) / soilSpeed(soil)));
    }

    public static float soilSpeed(Item soil) {
        ensureLoaded();
        Soil s = soils.get(soil);
        return s == null ? 1.0f : s.speed();
    }

    public static float soilDropMultiplier(Item soil) {
        ensureLoaded();
        Soil s = soils.get(soil);
        return s == null ? 1.0f : s.dropMultiplier();
    }

    /** Whether this tree can grow on this soil (they share at least one soil group). */
    public static boolean accepts(String type, Item soil) {
        ensureLoaded();
        Tree tree = trees.get(type);
        Soil s = soils.get(soil);
        if (tree == null || s == null) {
            return false;
        }
        for (String group : s.groups()) {
            if (tree.soilGroups().contains(group)) {
                return true;
            }
        }
        return false;
    }

    public static List<Item> acceptedSoils(String type) {
        ensureLoaded();
        List<Item> result = new ArrayList<>();
        for (Item soil : soils.keySet()) {
            if (accepts(type, soil)) {
                result.add(soil);
            }
        }
        return result;
    }

    public static List<DropEntry> getDrops(String type) {
        ensureLoaded();
        Tree tree = trees.get(type);
        return tree == null ? List.of() : tree.drops();
    }

    /** Rolls every entry independently and returns whatever dropped this cycle. */
    public static List<ItemStack> roll(String type, RandomSource random) {
        return roll(type, random, 1.0f);
    }

    /** Same, with the soil's drop multiplier applied to every chance (clamped to 0..1). */
    public static List<ItemStack> roll(String type, RandomSource random, float chanceMultiplier) {
        List<ItemStack> result = new ArrayList<>();
        for (DropEntry entry : getDrops(type)) {
            float chance = Math.min(1.0f, Math.max(0.0f, entry.chance() * chanceMultiplier));
            if (random.nextFloat() < chance) {
                int amount = random.nextInt(entry.max() - entry.min() + 1) + entry.min();
                if (amount > 0) {
                    result.add(new ItemStack(entry.item(), amount));
                }
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ loading

    /** Loaded on first use, which is after every mod has registered its items. */
    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        synchronized (BonsaiDrops.class) {
            if (loaded) {
                return;
            }
            Path root = FabricLoader.getInstance().getConfigDir().resolve(BonsaiOrchardsMod.MOD_ID);
            try {
                Path soilDir = root.resolve("soils");
                if (!Files.isDirectory(soilDir)) {
                    writeDefaultSoils(soilDir);
                }
                Path treeDir = root.resolve("trees");
                if (!Files.isDirectory(treeDir)) {
                    writeDefaultTrees(treeDir);
                }
                soils = loadSoils(soilDir);
                trees = loadTrees(treeDir);
            } catch (IOException | RuntimeException e) {
                BonsaiOrchardsMod.LOGGER.error("Could not load Bonsai Orchards config from {}", root, e);
            }
            BonsaiOrchardsMod.LOGGER.info("Bonsai Orchards loaded {} trees and {} soils from {}",
                    trees.size(), soils.size(), root);
            loaded = true;
        }
    }

    private static List<Path> jsonFiles(Path dir) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.filter(p -> p.getFileName().toString().endsWith(".json")).sorted().toList();
        }
    }

    private static Map<Item, Soil> loadSoils(Path dir) throws IOException {
        Map<Item, Soil> result = new LinkedHashMap<>();
        for (Path file : jsonFiles(dir)) {
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                Item item = lookup(o.get("item").getAsString());
                if (item == null) {
                    BonsaiOrchardsMod.LOGGER.warn("Skipping soil {}: unknown item", file.getFileName());
                    continue;
                }
                float speed = o.has("speed") ? o.get("speed").getAsFloat() : 1.0f;
                float drops = o.has("dropMultiplier") ? o.get("dropMultiplier").getAsFloat() : 1.0f;
                result.put(item, new Soil(item, speed, drops, strings(o, "groups")));
            } catch (RuntimeException e) {
                BonsaiOrchardsMod.LOGGER.warn("Skipping soil {}: {}", file.getFileName(), e.toString());
            }
        }
        return result;
    }

    private static Map<String, Tree> loadTrees(Path dir) throws IOException {
        List<Tree> list = new ArrayList<>();
        for (Path file : jsonFiles(dir)) {
            String name = file.getFileName().toString();
            String id = name.substring(0, name.length() - ".json".length());
            try (Reader reader = Files.newBufferedReader(file)) {
                JsonObject o = JsonParser.parseReader(reader).getAsJsonObject();
                Item sapling = lookup(o.get("sapling").getAsString());
                if (sapling == null) {
                    BonsaiOrchardsMod.LOGGER.warn("Skipping tree {}: unknown sapling item", name);
                    continue;
                }
                int order = o.has("order") ? o.get("order").getAsInt() : 1000;
                int ticks = Math.max(1, o.get("cycleTicks").getAsInt());
                List<DropEntry> drops = new ArrayList<>();
                if (o.has("drops")) {
                    for (JsonElement element : o.getAsJsonArray("drops")) {
                        JsonObject d = element.getAsJsonObject();
                        Item item = lookup(d.get("item").getAsString());
                        if (item == null) {
                            BonsaiOrchardsMod.LOGGER.warn("Tree {}: skipping drop with unknown item {}", name, d.get("item"));
                            continue;
                        }
                        int min = d.has("min") ? d.get("min").getAsInt() : 1;
                        int max = Math.max(min, d.has("max") ? d.get("max").getAsInt() : min);
                        drops.add(new DropEntry(item, d.get("chance").getAsFloat(), min, max));
                    }
                }
                list.add(new Tree(id, order, sapling, ticks, strings(o, "soilGroups"), List.copyOf(drops)));
            } catch (RuntimeException e) {
                BonsaiOrchardsMod.LOGGER.warn("Skipping tree {}: {}", name, e.toString());
            }
        }
        list.sort(Comparator.comparingInt(Tree::order).thenComparing(Tree::id));
        Map<String, Tree> result = new LinkedHashMap<>();
        for (Tree tree : list) {
            result.put(tree.id(), tree);
        }
        return result;
    }

    private static Set<String> strings(JsonObject o, String key) {
        Set<String> result = new HashSet<>();
        if (o.has(key)) {
            for (JsonElement e : o.getAsJsonArray(key)) {
                result.add(e.getAsString());
            }
        }
        return result;
    }

    private static Item lookup(String id) {
        Identifier identifier = Identifier.tryParse(id);
        if (identifier == null) {
            return null;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(identifier).orElse(null);
        return item == Items.AIR ? null : item;
    }

    private static String idOf(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }

    // ------------------------------------------------------------------ default files

    private static void writeDefaultSoils(Path dir) throws IOException {
        Files.createDirectories(dir);
        Object[][] defaults = {
                {Items.DIRT, 1.0, 1.0, "plain"}, {Items.COARSE_DIRT, 1.0, 1.0, "plain"},
                {Items.SAND, 1.0, 1.0, "plain"}, {Items.RED_SAND, 1.0, 1.0, "plain"},
                {Items.GRAVEL, 1.0, 1.0, "plain"}, {Items.CLAY, 1.0, 1.0, "plain"},
                {Items.TERRACOTTA, 1.0, 1.0, "plain"},
                {Items.GRASS_BLOCK, 1.15, 1.0, "rich"}, {Items.PODZOL, 1.15, 1.0, "rich"},
                {Items.ROOTED_DIRT, 1.15, 1.0, "rich"}, {Items.MOSS_BLOCK, 1.15, 1.0, "rich"},
                {Items.MYCELIUM, 1.15, 1.0, "rich"},
                {Items.MUD, 1.0, 1.1, "mud"},
                {Items.CRIMSON_NYLIUM, 1.0, 1.0, "nether"}, {Items.WARPED_NYLIUM, 1.0, 1.0, "nether"},
                {Items.SOUL_SOIL, 1.0, 1.0, "nether"}
        };
        for (Object[] row : defaults) {
            Item item = (Item) row[0];
            JsonObject o = new JsonObject();
            o.addProperty("item", idOf(item));
            o.addProperty("speed", ((Number) row[1]).floatValue());
            o.addProperty("dropMultiplier", ((Number) row[2]).floatValue());
            JsonArray groups = new JsonArray();
            groups.add((String) row[3]);
            o.add("groups", groups);
            Files.writeString(dir.resolve(BuiltInRegistries.ITEM.getKey(item).getPath() + ".json"), GSON.toJson(o));
        }
    }

    private static void writeDefaultTrees(Path dir) throws IOException {
        Files.createDirectories(dir);
        int order = 0;
        for (String type : BonsaiOrchardsMod.TREE_TYPES) {
            Item sapling = BonsaiOrchardsMod.SAPLINGS.get(type);
            writeTree(dir, type, order++, sapling, defaultCycle(type),
                    List.of("plain", "rich", "mud"), defaultMineralDrops(type));
        }
        for (Map.Entry<String, Item> entry : DEFAULT_VANILLA.entrySet()) {
            String type = entry.getKey();
            List<String> groups = type.equals("mangrove") ? List.of("mud")
                    : type.endsWith("_fungus") ? List.of("nether")
                    : List.of("plain", "rich", "mud");
            writeTree(dir, type, order++, entry.getValue(), 200, groups, defaultVanillaDrops(type, entry.getValue()));
        }
    }

    private static void writeTree(Path dir, String id, int order, Item sapling, int ticks,
                                  List<String> groups, List<DropEntry> drops) throws IOException {
        if (sapling == null) {
            return;
        }
        JsonObject o = new JsonObject();
        o.addProperty("order", order);
        o.addProperty("sapling", idOf(sapling));
        o.addProperty("cycleTicks", ticks);
        JsonArray g = new JsonArray();
        groups.forEach(g::add);
        o.add("soilGroups", g);
        JsonArray array = new JsonArray();
        for (DropEntry drop : drops) {
            JsonObject d = new JsonObject();
            d.addProperty("item", idOf(drop.item()));
            d.addProperty("chance", drop.chance());
            d.addProperty("min", drop.min());
            d.addProperty("max", drop.max());
            array.add(d);
        }
        o.add("drops", array);
        Files.writeString(dir.resolve(id + ".json"), GSON.toJson(o));
    }

    private static int defaultCycle(String type) {
        return switch (type) {
            case "dirt", "gravel", "sand" -> 60;
            case "oak", "clay", "netherrack" -> 90;
            case "coal" -> 100;
            case "iron", "redstone", "lapis", "quartz" -> 120;
            case "gold", "glowstone" -> 140;
            case "obsidian" -> 160;
            default -> 200;
        };
    }

    private static List<DropEntry> defaultMineralDrops(String type) {
        int variant = 0;
        for (int i = 0; i < BonsaiOrchardsMod.TREE_TYPES.length; i++) {
            if (BonsaiOrchardsMod.TREE_TYPES[i].equals(type)) {
                variant = i % LOGS.length;
                break;
            }
        }
        List<DropEntry> drops = new ArrayList<>();
        Item resin = BonsaiOrchardsMod.RESINS.get(type);
        Item acorn = BonsaiOrchardsMod.ACORNS.get(type);
        if (resin != null) drops.add(new DropEntry(resin, 0.75f, 1, 2));
        if (acorn != null) drops.add(new DropEntry(acorn, 0.70f, 1, 2));
        drops.add(new DropEntry(LOGS[variant], 0.60f, 1, 3));
        drops.add(new DropEntry(Items.STICK, 0.35f, 1, 2));
        Item ownSapling = BonsaiOrchardsMod.SAPLINGS.get(type);
        if (ownSapling != null) {
            drops.add(new DropEntry(ownSapling, 0.05f, 1, 1));
        }
        if (type.equals("oak")) {
            drops.add(new DropEntry(Items.APPLE, 0.05f, 1, 1));
        }
        return drops;
    }

    private static List<DropEntry> defaultVanillaDrops(String type, Item sapling) {
        List<DropEntry> drops = new ArrayList<>();
        Item log = switch (type) {
            case "spruce" -> Items.SPRUCE_LOG;
            case "birch" -> Items.BIRCH_LOG;
            case "jungle" -> Items.JUNGLE_LOG;
            case "acacia" -> Items.ACACIA_LOG;
            case "dark_oak" -> Items.DARK_OAK_LOG;
            case "pale_oak" -> Items.PALE_OAK_LOG;
            case "cherry" -> Items.CHERRY_LOG;
            case "mangrove" -> Items.MANGROVE_LOG;
            case "crimson_fungus" -> Items.CRIMSON_STEM;
            case "warped_fungus" -> Items.WARPED_STEM;
            default -> Items.OAK_LOG;
        };
        drops.add(new DropEntry(log, 1.0f, 2, 4));
        if (!type.endsWith("_fungus")) {
            drops.add(new DropEntry(Items.STICK, 0.5f, 1, 3));
        }
        switch (type) {
            case "dark_oak" -> drops.add(new DropEntry(Items.APPLE, 0.15f, 1, 1));
            case "mangrove" -> drops.add(new DropEntry(Items.MANGROVE_ROOTS, 0.5f, 1, 2));
            case "crimson_fungus" -> {
                drops.add(new DropEntry(Items.NETHER_WART_BLOCK, 0.6f, 1, 2));
                drops.add(new DropEntry(Items.SHROOMLIGHT, 0.25f, 1, 1));
                drops.add(new DropEntry(Items.WEEPING_VINES, 0.3f, 1, 2));
            }
            case "warped_fungus" -> {
                drops.add(new DropEntry(Items.WARPED_WART_BLOCK, 0.6f, 1, 2));
                drops.add(new DropEntry(Items.SHROOMLIGHT, 0.25f, 1, 1));
                drops.add(new DropEntry(Items.TWISTING_VINES, 0.3f, 1, 2));
            }
            default -> { }
        }
        drops.add(new DropEntry(sapling, 0.35f, 1, 2));
        return drops;
    }
}
