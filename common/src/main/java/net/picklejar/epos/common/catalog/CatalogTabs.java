package net.picklejar.epos.common.catalog;

import dev.theroer.datacraft.common.spec.CreativeTabEntry;

public final class CatalogTabs {
    private CatalogTabs() {}

    public static final CreativeTabEntry STONE_EPOS = new CreativeTabEntry("epos:epos_stone_tab");
    public static final CreativeTabEntry WOOD_EPOS = new CreativeTabEntry("epos:epos_wood_tab");
    public static final CreativeTabEntry NATURE_EPOS = new CreativeTabEntry("epos:epos_nature_tab");
    public static final CreativeTabEntry METALS_EPOS = new CreativeTabEntry("epos:epos_ores_tab");
    public static final CreativeTabEntry SMITHING_EPOS = new CreativeTabEntry("epos:epos_smithing_tab");
    public static final CreativeTabEntry MATERIALS_EPOS = new CreativeTabEntry("epos:epos_ingredients_tab");
    public static final CreativeTabEntry FOOD_EPOS = new CreativeTabEntry("epos:epos_food_tab");
    public static final CreativeTabEntry WEAPONS_EPOS = new CreativeTabEntry("epos:epos_weapons_tab");
    public static final CreativeTabEntry EQUIPMENT_EPOS = new CreativeTabEntry("epos:epos_equipment_tab");
    public static final CreativeTabEntry TRAVEL_EPOS = new CreativeTabEntry("epos:epos_travel_tab");
    public static final CreativeTabEntry CREATURES_EPOS = new CreativeTabEntry("epos:epos_creatures_tab");

    public static final CreativeTabEntry BLOCKS_EPOS = STONE_EPOS;
    public static final CreativeTabEntry ORES_EPOS = METALS_EPOS;
    public static final CreativeTabEntry INGREDIENTS_EPOS = MATERIALS_EPOS;
    public static final CreativeTabEntry COMBAT_EPOS = WEAPONS_EPOS;
}
