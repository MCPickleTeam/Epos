package net.picklejar.epos.common.catalog.blocks;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import net.picklejar.epos.common.catalog.CatalogTabs;

import java.util.Arrays;
import java.util.List;

public final class LitterBlocks {
    private static final String LEAFY = "minecraft:oak_leaves";

    private LitterBlocks() {
    }

    public enum Entry implements BlockDefinition {
        PEBBLE("pebble", null, true),
        LOOSE_FLINT("loose_flint", "minecraft:stone", true),
        LOOSE_STICKS("loose_sticks", "minecraft:oak_planks", false),
        WILLOW_STRANDS("willow_strands", "minecraft:pale_hanging_moss", true, "epos:hanging_strands"),
        IVY("ivy", "minecraft:vine", true, "epos:creeper", true),
        TREE_MOSS("tree_moss", "minecraft:vine", true, "epos:creeper"),
        TREE_LICHEN("tree_lichen", "minecraft:vine", true, "epos:creeper"),
        RASPBERRY_BUSH("raspberry_bush", LEAFY, true, "epos:thorny_berry_bush", true),
        CURRANT_BUSH("currant_bush", LEAFY, true, "epos:berry_bush", true),
        BLACKTHORN("blackthorn", LEAFY, true, "epos:thicket", true),
        WITHERED_GRASS("withered_grass", "minecraft:short_dry_grass", true, "epos:dead_grass"),
        WILD_WHEAT("wild_wheat", "minecraft:short_dry_grass", true, "epos:dead_grass"),
        WILD_RYE("wild_rye", "minecraft:short_dry_grass", true, "epos:dead_grass"),
        WILD_OATS("wild_oats", "minecraft:short_dry_grass", true, "epos:dead_grass"),
        RYE("rye", "minecraft:wheat", false, "epos:grain_crop"),
        OAT("oat", "minecraft:wheat", false, "epos:grain_crop"),
        WILD_STRAWBERRY("wild_strawberry", "minecraft:sweet_berry_bush", true, "epos:creeping_berries", true);

        private final String id;
        private final String base;
        private final boolean shown;
        private final String plant;
        private final boolean grassy;

        Entry(String id, String base, boolean shown) {
            this(id, base, shown, null, false);
        }

        Entry(String id, String base, boolean shown, String plant) {
            this(id, base, shown, plant, false);
        }

        Entry(String id, String base, boolean shown, String plant, boolean grassy) {
            this.grassy = grassy;
            this.plant = plant;
            this.id = id;
            this.base = base;
            this.shown = shown;
        }

        @Override
        public String id() {
            return id;
        }

        public static List<String> grassyIds() {
            return Arrays.stream(values()).filter(entry -> entry.grassy).map(Entry::id).toList();
        }

        @Override
        public BlockEntry toEntry() {
            if (LEAFY.equals(base)) {
                return BlockEntry.builder(id).factory(plant).ownModel().baseBlock(base).strength(0.2f, 0.2f).dropSelf()
                        .blockTag("minecraft:leaves").creativeTab(CatalogTabs.NATURE_EPOS).build();
            }
            if (plant != null) {
                BlockEntry.Builder growing = BlockEntry.builder(id).factory(plant).ownModel().baseBlock(base).strength(0, 0).dropSelf();
                return (shown ? growing.creativeTab(CatalogTabs.NATURE_EPOS) : growing).build();
            }
            if (base == null) {
                return BlockEntry.builder(id).factory("epos:ground_litter").onStones().template("epos:pebble").itemTag("epos:pebbles").blockTag("epos:gathered")
                        .strength(0, 0).creativeTab(CatalogTabs.MATERIALS_EPOS).build();
            }
            BlockEntry.Builder builder = BlockEntry.builder(id).factory("epos:ground_litter").ownModel().baseBlock(base).strength(0, 0).dropSelf().blockTag("epos:gathered");
            return (shown ? builder.creativeTab(CatalogTabs.MATERIALS_EPOS) : builder).build();
        }
    }
}
