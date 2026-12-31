package net.picklejar.ignemadferrum.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockCatalogEntry;
import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockType;
import dev.theroer.datacraft.common.spec.CreativeTabEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import net.picklejar.ignemadferrum.common.catalog.CatalogTabs;

import java.util.Arrays;
import java.util.List;

public final class BuildingBlocks {
    private BuildingBlocks() {}

    private static final List<CreativeTabEntry> STONE_TABS = List.of(CatalogTabs.STONE_IAF);
    private static final List<CreativeTabEntry> WOOD_TABS = List.of(CatalogTabs.WOOD_IAF);
    private static final List<CreativeTabEntry> NATURE_TABS = List.of(CatalogTabs.NATURE_IAF);

    static List<CreativeTabEntry> tabsFor(BlockType type) {
        return switch (type.name()) {
            case "LOG", "PLANKS" -> WOOD_TABS;
            case "NATURAL_STONE", "ARTIFICIAL_STONE" -> STONE_TABS;
            default -> NATURE_TABS;
        };
    }

    private record SaplingDrop(String itemId, String featureId) {
        private SaplingDrop(String itemId) {
            this(itemId, null);
        }
    }
    private record Linked(String id) {}
    private record Grassy() {}

    public enum Entry implements BlockCatalogEntry.Data {
        RED_SLATE("red_slate", BlockType.NATURAL_STONE, true),
        RED_SLATE_POLISHED("red_slate_polished", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_BRICKS("red_slate_bricks", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_TILES_BRICKS("red_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        RED_SLATE_BRICKS_MOSSY("red_slate_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        ALABASTER_BLOCK("alabaster_block", BlockType.NATURAL_STONE, true),
        ALABASTER_POLISHED("alabaster_polished", BlockType.ARTIFICIAL_STONE),
        ALABASTER_BRICKS("alabaster_bricks", BlockType.ARTIFICIAL_STONE),
        ALABASTER_TILES_BRICKS("alabaster_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        ALABASTER_TILES_BRICKS_CRACKED("alabaster_tiles_bricks_cracked", BlockType.ARTIFICIAL_STONE, "minecraft:cracked_stone_bricks"),
        ALABASTER_BRICKS_MOSSY("alabaster_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        GREY_GRANITE("grey_granite", BlockType.NATURAL_STONE, true),
        GREY_GRANITE_POLISHED("grey_granite_polished", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_BRICKS("grey_granite_bricks", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_TILES_BRICKS("grey_granite_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        GREY_GRANITE_BRICKS_MOSSY("grey_granite_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        AUTUMN_SLATE("autumn_slate", BlockType.NATURAL_STONE, true),
        AUTUMN_SLATE_POLISHED("autumn_slate_polished", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_BRICKS("autumn_slate_bricks", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_TILES_BRICKS("autumn_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        AUTUMN_SLATE_BRICKS_MOSSY("autumn_slate_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        LIMESTONE("limestone", BlockType.NATURAL_STONE, true),
        LIMESTONE_POLISHED("limestone_polished", BlockType.ARTIFICIAL_STONE),
        LIMESTONE_BRICKS("limestone_bricks", BlockType.ARTIFICIAL_STONE),
        LIMESTONE_BRICKS_MOSSY("limestone_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        LIMESTONE_TILES_BRICKS("limestone_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        GNEISS("gneiss", BlockType.NATURAL_STONE, true),
        GNEISS_POLISHED("gneiss_polished", BlockType.ARTIFICIAL_STONE),
        GNEISS_BRICKS("gneiss_bricks", BlockType.ARTIFICIAL_STONE),
        GNEISS_BRICKS_MOSSY("gneiss_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        GNEISS_TILES_BRICKS("gneiss_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        BUFF_SANDSTONE("buff_sandstone", BlockType.NATURAL_STONE, true),
        BUFF_SANDSTONE_POLISHED("buff_sandstone_polished", BlockType.ARTIFICIAL_STONE),
        BUFF_SANDSTONE_BRICKS("buff_sandstone_bricks", BlockType.ARTIFICIAL_STONE),
        BUFF_SANDSTONE_BRICKS_MOSSY("buff_sandstone_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        BUFF_SANDSTONE_TILES_BRICKS("buff_sandstone_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        GREYWACKE("greywacke", BlockType.NATURAL_STONE, true),
        GREYWACKE_POLISHED("greywacke_polished", BlockType.ARTIFICIAL_STONE),
        GREYWACKE_BRICKS("greywacke_bricks", BlockType.ARTIFICIAL_STONE),
        GREYWACKE_BRICKS_MOSSY("greywacke_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        GREYWACKE_TILES_BRICKS("greywacke_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        DARK_SLATE("dark_slate", BlockType.NATURAL_STONE, true),
        DARK_SLATE_POLISHED("dark_slate_polished", BlockType.ARTIFICIAL_STONE),
        DARK_SLATE_BRICKS("dark_slate_bricks", BlockType.ARTIFICIAL_STONE),
        DARK_SLATE_BRICKS_MOSSY("dark_slate_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        DARK_SLATE_TILES_BRICKS("dark_slate_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        GYPSUM("gypsum", BlockType.NATURAL_STONE, true),
        GYPSUM_POLISHED("gypsum_polished", BlockType.ARTIFICIAL_STONE),
        GYPSUM_BRICKS("gypsum_bricks", BlockType.ARTIFICIAL_STONE),
        GYPSUM_BRICKS_MOSSY("gypsum_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        GYPSUM_TILES_BRICKS("gypsum_tiles_bricks", BlockType.ARTIFICIAL_STONE),
        SHELL_LIMESTONE("shell_limestone", BlockType.NATURAL_STONE, true),
        SHELL_LIMESTONE_POLISHED("shell_limestone_polished", BlockType.ARTIFICIAL_STONE),
        SHELL_LIMESTONE_BRICKS("shell_limestone_bricks", BlockType.ARTIFICIAL_STONE),
        SHELL_LIMESTONE_BRICKS_MOSSY("shell_limestone_bricks_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_stone_bricks"),
        SHELL_LIMESTONE_TILES_BRICKS("shell_limestone_tiles_bricks", BlockType.ARTIFICIAL_STONE),

        RED_SLATE_COBBLED("red_slate_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        RED_SLATE_COBBLED_MOSSY("red_slate_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        ALABASTER_COBBLED("alabaster_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        ALABASTER_COBBLED_MOSSY("alabaster_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        GREY_GRANITE_COBBLED("grey_granite_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        GREY_GRANITE_COBBLED_MOSSY("grey_granite_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        AUTUMN_SLATE_COBBLED("autumn_slate_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        AUTUMN_SLATE_COBBLED_MOSSY("autumn_slate_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        LIMESTONE_COBBLED("limestone_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        LIMESTONE_COBBLED_MOSSY("limestone_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        GNEISS_COBBLED("gneiss_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        GNEISS_COBBLED_MOSSY("gneiss_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        BUFF_SANDSTONE_COBBLED("buff_sandstone_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        BUFF_SANDSTONE_COBBLED_MOSSY("buff_sandstone_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        GREYWACKE_COBBLED("greywacke_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        GREYWACKE_COBBLED_MOSSY("greywacke_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        DARK_SLATE_COBBLED("dark_slate_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        DARK_SLATE_COBBLED_MOSSY("dark_slate_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        GYPSUM_COBBLED("gypsum_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        GYPSUM_COBBLED_MOSSY("gypsum_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        SHELL_LIMESTONE_COBBLED("shell_limestone_cobbled", BlockType.ARTIFICIAL_STONE, "minecraft:cobblestone"),
        SHELL_LIMESTONE_COBBLED_MOSSY("shell_limestone_cobbled_mossy", BlockType.ARTIFICIAL_STONE, "minecraft:mossy_cobblestone"),
        QUAGMIRE("quagmire", BlockType.QUICKSAND),
        CATTAIL("cattail", BlockType.WATER_BASED_PLANT),
        BULRUSH("bulrush", BlockType.WATER_BASED_PLANT),
        PONDWEED("pondweed", BlockType.SUBMERGED_PLANT),
        LAVENDER("lavender", BlockType.PLANT),
        FEATHER_GRASS("feather_grass", BlockType.PLANT),
        SEDGE("sedge", BlockType.PLANT, new Grassy()),
        REEDGRASS("reedgrass", BlockType.PLANT, new Grassy()),
        NETTLE("nettle", BlockType.PLANT, new Grassy()),
        BRACKEN("bracken", BlockType.PLANT, new Grassy()),
        HEATHER("heather", BlockType.PLANT, new Grassy()),
        YELLOW_IRIS("yellow_iris", BlockType.PLANT, new Grassy()),

        SALT_SAND("salt_sand", BlockType.FALLING),
        SALT_SANDSTONE("salt_sandstone", BlockType.NATURAL_STONE, "minecraft:sandstone", ToolTier.NONE, 0.8f, 0.8f),
        SALT_SANDSTONE_BUDDING("salt_sandstone_budding", BlockType.BUDDING, new Linked("salt_crystal")),
        SALT_CRYSTAL("salt_crystal", BlockType.CRYSTAL, new Linked("salt_shard")),
        ROTTEN_LOG("rotten_log", BlockType.LOG),

        ASPEN_LOG("aspen_log", BlockType.LOG),
        STRIPPED_ASPEN_LOG("stripped_aspen_log", BlockType.LOG),
        ASPEN_PLANKS("aspen_planks", BlockType.PLANKS),
        ASPEN_LEAVES("aspen_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:birch_sapling")),
        BAOBAB_LOG("baobab_log", BlockType.LOG),
        STRIPPED_BAOBAB_LOG("stripped_baobab_log", BlockType.LOG),
        BAOBAB_PLANKS("baobab_planks", BlockType.PLANKS),
        BAOBAB_LEAVES("baobab_leaves", BlockType.LEAVES, new SaplingDrop("baobab_sapling", "epos:baobab")),
        BEECH_LOG("beech_log", BlockType.LOG),
        STRIPPED_BEECH_LOG("stripped_beech_log", BlockType.LOG),
        BEECH_PLANKS("beech_planks", BlockType.PLANKS),
        BEECH_LEAVES("beech_leaves", BlockType.LEAVES, new SaplingDrop("beech_sapling", "epos:beech")),
        CEDAR_LOG("cedar_log", BlockType.LOG),
        STRIPPED_CEDAR_LOG("stripped_cedar_log", BlockType.LOG),
        CEDAR_PLANKS("cedar_planks", BlockType.PLANKS),
        CEDAR_LEAVES("cedar_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        CYPRESS_LOG("cypress_log", BlockType.LOG),
        STRIPPED_CYPRESS_LOG("stripped_cypress_log", BlockType.LOG),
        CYPRESS_PLANKS("cypress_planks", BlockType.PLANKS),
        CYPRESS_LEAVES("cypress_leaves", BlockType.LEAVES, new SaplingDrop("cypress_sapling", "epos:cypress")),
        FIR_LOG("fir_log", BlockType.LOG),
        STRIPPED_FIR_LOG("stripped_fir_log", BlockType.LOG),
        FIR_PLANKS("fir_planks", BlockType.PLANKS),
        FIR_LEAVES("fir_leaves", BlockType.LEAVES, new SaplingDrop("fir_sapling", "epos:fir")),
        HORNBEAM_LOG("hornbeam_log", BlockType.LOG),
        STRIPPED_HORNBEAM_LOG("stripped_hornbeam_log", BlockType.LOG),
        HORNBEAM_PLANKS("hornbeam_planks", BlockType.PLANKS),
        HORNBEAM_LEAVES("hornbeam_leaves", BlockType.LEAVES, new SaplingDrop("hornbeam_sapling", "epos:hornbeam")),
        LARCH_LOG("larch_log", BlockType.LOG),
        STRIPPED_LARCH_LOG("stripped_larch_log", BlockType.LOG),
        LARCH_PLANKS("larch_planks", BlockType.PLANKS),
        LARCH_LEAVES("larch_leaves", BlockType.LEAVES, new SaplingDrop("larch_sapling", "epos:larch")),
        LINDEN_LOG("linden_log", BlockType.LOG),
        STRIPPED_LINDEN_LOG("stripped_linden_log", BlockType.LOG),
        LINDEN_PLANKS("linden_planks", BlockType.PLANKS),
        LINDEN_LEAVES("linden_leaves", BlockType.LEAVES, new SaplingDrop("linden_sapling", "epos:linden")),
        MAHOGANY_LOG("mahogany_log", BlockType.LOG),
        STRIPPED_MAHOGANY_LOG("stripped_mahogany_log", BlockType.LOG),
        MAHOGANY_PLANKS("mahogany_planks", BlockType.PLANKS),
        MAHOGANY_LEAVES("mahogany_leaves", BlockType.LEAVES, new SaplingDrop("mahogany_sapling", "epos:mahogany")),
        MANGROVE_LOG("mangrove_log", BlockType.LOG),
        STRIPPED_MANGROVE_LOG("stripped_mangrove_log", BlockType.LOG),
        MANGROVE_PLANKS("mangrove_planks", BlockType.PLANKS),
        MANGROVE_LEAVES("mangrove_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:mangrove_propagule")),
        MAPLE_LOG("maple_log", BlockType.LOG),
        STRIPPED_MAPLE_LOG("stripped_maple_log", BlockType.LOG),
        MAPLE_PLANKS("maple_planks", BlockType.PLANKS),
        MAPLE_LEAVES("maple_leaves", BlockType.LEAVES, new SaplingDrop("maple_sapling", "epos:maple")),
        PINE_LOG("pine_log", BlockType.LOG),
        STRIPPED_PINE_LOG("stripped_pine_log", BlockType.LOG),
        PINE_PLANKS("pine_planks", BlockType.PLANKS),
        PINE_LEAVES("pine_leaves", BlockType.LEAVES, new SaplingDrop("pine_sapling", "epos:pine")),
        REDWOOD_LOG("redwood_log", BlockType.LOG),
        STRIPPED_REDWOOD_LOG("stripped_redwood_log", BlockType.LOG),
        REDWOOD_PLANKS("redwood_planks", BlockType.PLANKS),
        REDWOOD_LEAVES("redwood_leaves", BlockType.LEAVES, new SaplingDrop("minecraft:spruce_sapling")),
        WILLOW_LOG("willow_log", BlockType.LOG),
        STRIPPED_WILLOW_LOG("stripped_willow_log", BlockType.LOG),
        WILLOW_PLANKS("willow_planks", BlockType.PLANKS),
        WILLOW_LEAVES("willow_leaves", BlockType.LEAVES, new SaplingDrop("willow_sapling", "epos:willow")),
        OLIVE_LOG("olive_log", BlockType.LOG),
        STRIPPED_OLIVE_LOG("stripped_olive_log", BlockType.LOG),
        OLIVE_PLANKS("olive_planks", BlockType.PLANKS),
        OLIVE_LEAVES("olive_leaves", BlockType.LEAVES, new SaplingDrop("olive_sapling", "epos:olive")),
        PALM_LOG("palm_log", BlockType.LOG),
        STRIPPED_PALM_LOG("stripped_palm_log", BlockType.LOG),
        PALM_PLANKS("palm_planks", BlockType.PLANKS),
        PALM_LEAVES("palm_leaves", BlockType.LEAVES, new SaplingDrop("palm_sapling", "epos:date_palm")),
        CHARRED_LOG("charred_log", BlockType.LOG),
        STRIPPED_CHARRED_LOG("stripped_charred_log", BlockType.LOG),
        CHARRED_PLANKS("charred_planks", BlockType.PLANKS);

        private final String id;
        private final BlockType type;
        private final String baseBlock;
        private final ToolTier tier;
        private final float hardness;
        private final float resistance;
        private final boolean isOreHost;
        private final String sideTexture;
        private final String endTexture;
        private final String linkedId;
        private final String saplingFeatureId;
        private final boolean grassy;

        Entry(String id, BlockType type) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null, null);
        }

        Entry(String id, BlockType type, boolean isOreHost) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), isOreHost, null, null, null);
        }

        Entry(String id, BlockType type, String baseBlock) {
            this(id, type, baseBlock, type.defaultTier(),
                    type.defaultHardness(), type.defaultResistance(), false, null, null, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance) {
            this(id, type, baseBlock, tier, hardness, resistance, false, null, null, null);
        }

        Entry(String id, BlockType type, SaplingDrop saplingDrop) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(), type.defaultHardness(), type.defaultResistance(),
                    false, null, null, saplingDrop.itemId(), false, saplingDrop.featureId());
        }

        Entry(String id, BlockType type, Linked linked) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(), type.defaultHardness(), type.defaultResistance(),
                    false, null, null, linked.id());
        }

        Entry(String id, BlockType type, Grassy grassy) {
            this(id, type, type.defaultBaseBlock(), type.defaultTier(), type.defaultHardness(), type.defaultResistance(),
                    false, null, null, null, true, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance,
              boolean isOreHost, String sideTexture, String endTexture, String linkedId) {
            this(id, type, baseBlock, tier, hardness, resistance, isOreHost, sideTexture, endTexture, linkedId, false, null);
        }

        Entry(String id, BlockType type, String baseBlock, ToolTier tier, float hardness, float resistance,
              boolean isOreHost, String sideTexture, String endTexture, String linkedId, boolean grassy,
              String saplingFeatureId) {
            this.id = id;
            this.type = type;
            this.baseBlock = baseBlock;
            this.tier = tier;
            this.hardness = hardness;
            this.resistance = resistance;
            this.isOreHost = isOreHost;
            this.sideTexture = sideTexture;
            this.endTexture = endTexture;
            this.linkedId = linkedId;
            this.grassy = grassy;
            this.saplingFeatureId = saplingFeatureId;
        }

        @Override public String id() { return id; }
        @Override public BlockType type() { return type; }
        @Override public String baseBlock() { return baseBlock; }
        @Override public ToolTier tier() { return tier; }
        @Override public float hardness() { return hardness; }
        @Override public float resistance() { return resistance; }
        @Override public boolean isOreHost() { return isOreHost; }
        @Override public String sideTexture() { return sideTexture; }
        @Override public String endTexture() { return endTexture; }
        @Override public String saplingDropItemId() { return linkedId; }
        @Override public String saplingFeatureId() { return saplingFeatureId; }
        @Override public String linkedId() { return linkedId; }

        public static List<String> grassyIds() {
            return Arrays.stream(values()).filter(entry -> entry.grassy).map(Entry::id).toList();
        }

        public BlockEntry toEntry() {
            if (grassy) {
                return BlockPresets.plant(id, baseBlock, hardness, resistance).ownModel().creativeTabs(tabsFor(type)).build();
            }
            if (type == BlockType.WATER_BASED_PLANT) {
                return BlockPresets.waterBasedPlant(id, baseBlock, hardness, resistance).factory("epos:marsh_plant")
                        .creativeTabs(tabsFor(type)).build();
            }
            return BlockCatalogEntry.build(this, tabsFor(type));
        }
    }
}
