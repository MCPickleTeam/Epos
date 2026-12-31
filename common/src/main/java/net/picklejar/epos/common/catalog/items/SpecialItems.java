package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.ItemEntry;
import dev.theroer.datacraft.common.spec.ToolTier;
import dev.theroer.datacraft.common.spec.WeaponForm;
import net.picklejar.epos.common.catalog.CatalogTabs;

public final class SpecialItems {
    private SpecialItems() {
    }

    public enum Entry implements ItemDefinition {
        FIRE_DRILL(ItemEntry.builder("fire_drill").factory("epos:fire_drill").durability(12).tab(CatalogTabs.EQUIPMENT_EPOS)
                .recipe(RecipePresets.shapeless("fire_drill", 1, "minecraft:stick", "minecraft:stick", "fiber_twine", "fiber_twine"))
                .name("en_us", "Fire Drill").name("uk_ua", "Вогневе свердло")),
        POTASH(ItemEntry.builder("potash").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Potash").name("uk_ua", "Поташ")),
        STRAW_CLOTH(ItemEntry.builder("straw_cloth").tab(CatalogTabs.MATERIALS_EPOS)
                .recipe(RecipePresets.shaped("straw_cloth", 1, java.util.List.of("TT", "TT"), 'T', "fiber_twine"))
                .name("en_us", "Woven Straw Cloth").name("uk_ua", "Плетена солом'яна тканина")),
        LINEN_CLOTH(ItemEntry.builder("linen_cloth").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Linen Cloth").name("uk_ua", "Полотно")),
        WOOL_CLOTH(ItemEntry.builder("wool_cloth").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Woollen Cloth").name("uk_ua", "Сукно")),
        RAW_HIDE(ItemEntry.builder("raw_hide").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Raw Hide").name("uk_ua", "Сира шкура")),
        VENISON(ItemEntry.builder("venison").factory("epos:food", "3 0.3").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Raw Venison").name("uk_ua", "Сира оленина")),
        COOKED_VENISON(ItemEntry.builder("cooked_venison").factory("epos:food", "8 0.8").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Venison Steak").name("uk_ua", "Смажена оленина")),
        RYE_GRAIN(ItemEntry.builder("rye_grain").factory("epos:grain", "epos:rye").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Rye Grain").name("uk_ua", "Зерно жита")),
        OAT_GRAIN(ItemEntry.builder("oat_grain").factory("epos:grain", "epos:oat").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Oat Grain").name("uk_ua", "Зерно вівса")),
        SCRAPED_HIDE(ItemEntry.builder("scraped_hide").tab(CatalogTabs.MATERIALS_EPOS)
                .name("en_us", "Scraped Hide").name("uk_ua", "Вишкрябана шкура")),
        STRAW_SHEAF(ItemEntry.builder("straw_sheaf").tab(CatalogTabs.MATERIALS_EPOS)
                .recipe(RecipePresets.shaped("straw_sheaf", 1, java.util.List.of("FFF"), 'F', "dried_fiber"))
                .name("en_us", "Straw Sheaf").name("uk_ua", "Пучок соломи")),
        LINEN_BANDAGE(ItemEntry.builder("linen_bandage").factory("epos:bandage").stack(16)
                .tab(CatalogTabs.EQUIPMENT_EPOS)
                .recipe(RecipePresets.shapeless("linen_bandage", 2, "fiber_twine", "fiber_twine", "fiber_twine"))
                .name("en_us", "Linen Bandage").name("uk_ua", "Лляний бинт")),
        FENCING_MANUAL_COUNTER_CUT(manual("counter_cut", "Counter Cut", "зустрічний розтин")),
        FENCING_MANUAL_SMASH(manual("smash", "Smash", "розмашний удар")),
        FENCING_MANUAL_FALSE_EDGE(manual("false_edge", "False Edge", "фальшиве лезо")),
        FENCING_MANUAL_STRONG_EDGE(manual("strong_edge", "Strong Edge", "сильне лезо")),
        BANDIT_SPAWN_EGG(ItemEntry.builder("bandit_spawn_egg").factory("epos:npc_egg", "epos:bandit").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Bandit Spawn Egg").name("uk_ua", "Яйце виклику бандита")),
        CANCER_SPAWN_EGG(ItemEntry.builder("cancer_spawn_egg").factory("epos:spawn_egg", "epos:cancer").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Cancer Spawn Egg").name("uk_ua", "Яйце виклику жука-рака")),
        BOLOTNYK_SPAWN_EGG(ItemEntry.builder("bolotnyk_spawn_egg").factory("epos:spawn_egg", "epos:bolotnyk").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Bog Lurker Spawn Egg").name("uk_ua", "Яйце виклику болотника")),
        BLINDLING_SPAWN_EGG(ItemEntry.builder("blindling_spawn_egg").factory("epos:spawn_egg", "epos:blindling").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Blindling Spawn Egg").name("uk_ua", "Яйце виклику сліпця")),
        MOOSE_SPAWN_EGG(ItemEntry.builder("moose_spawn_egg").factory("epos:spawn_egg", "epos:moose").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Moose Spawn Egg").name("uk_ua", "Яйце виклику лося")),
        REARER_SPAWN_EGG(ItemEntry.builder("rearer_spawn_egg").factory("epos:spawn_egg", "epos:rearer").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Rearer Spawn Egg").name("uk_ua", "Яйце виклику дибуна")),
        BISON_SPAWN_EGG(ItemEntry.builder("bison_spawn_egg").factory("epos:spawn_egg", "epos:bison").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Bison Spawn Egg").name("uk_ua", "Яйце виклику зубра")),
        DEER_SPAWN_EGG(ItemEntry.builder("deer_spawn_egg").factory("epos:spawn_egg", "epos:deer").tab(CatalogTabs.CREATURES_EPOS)
                .name("en_us", "Red Deer Spawn Egg").name("uk_ua", "Яйце виклику оленя")),
        CREATURE_SPAWN_EGG(ItemEntry.builder("creature_spawn_egg").factory("epos:creature_egg")
                .name("en_us", "Creature Spawn Egg").name("uk_ua", "Яйце виклику істоти")),
        TONGS(ItemEntry.builder("tongs").factory("epos:tongs").stack(1).durability(400).ownItemModel()
                .tab(CatalogTabs.WEAPONS_EPOS)
                .name("en_us", "Tongs").name("uk_ua", "Ковальські кліщі")),
        DRAWPLATE(ItemEntry.builder("drawplate").factory("epos:drawplate").stack(1).durability(240)
                .tab(CatalogTabs.WEAPONS_EPOS)
                .name("en_us", "Draw Plate").name("uk_ua", "Волочильна дошка")),
        WOODEN_TONGS(ItemEntry.builder("wooden_tongs").factory("epos:tongs").stack(1).durability(24).ownItemModel()
                .tab(CatalogTabs.WEAPONS_EPOS)
                .name("en_us", "Wooden Tongs").name("uk_ua", "Дерев'яні кліщі")),
        STONE_HAMMER(ItemEntry.builder("stone_hammer").handheld()
                .weapon(new ItemEntry.WeaponSpec(ToolTier.STONE, 1.5F, -2.8F,
                        WeaponForm.HAMMER))
                .tab(CatalogTabs.WEAPONS_EPOS)
                .name("en_us", "Stone Hammer").name("uk_ua", "Кам'яний молот")),
        WOODEN_ROUND_SHIELD(ItemEntry.builder("wooden_round_shield").factory("epos:shield").stack(1).durability(180).ownModel(false)
                .tab(CatalogTabs.WEAPONS_EPOS)
                .name("en_us", "Wooden Round Shield").name("uk_ua", "Дерев'яний круглий щит")),
        COMMONER_SURVIVAL(ItemEntry.builder("commoner_survival").factory("epos:info_book").stack(1)
                .tab(CatalogTabs.TRAVEL_EPOS)
                .name("en_us", "Commoner's Survival").name("uk_ua", "Виживання простолюдина")),
        FIRE_TO_METAL_1(ItemEntry.builder("fire_to_metal_1").factory("epos:info_book").stack(1)
                .tab(CatalogTabs.TRAVEL_EPOS)
                .name("en_us", "From Fire to Metal, Volume I").name("uk_ua", "З вогню й до металу. Том I")),
        LORE_BOOK(ItemEntry.builder("lore_book").factory("epos:lore_book").stack(1)
                .tab(CatalogTabs.TRAVEL_EPOS)
                .name("en_us", "Chronicle of Terrumbra").name("uk_ua", "Хроніки Терумбри")),
        MAP_SCROLL(ItemEntry.builder("map_scroll").factory("epos:map_scroll").stack(16)
                .name("en_us", "Map Scroll").name("uk_ua", "Свиток-мапа")),
        BLUEPRINT(ItemEntry.builder("blueprint").texture("map_scroll").factory("epos:blueprint").stack(1)
                .tab(CatalogTabs.TRAVEL_EPOS)
                .name("en_us", "Blueprint").name("uk_ua", "Креслення"));

        private final ItemEntry.Builder builder;

        Entry(ItemEntry.Builder builder) {
            this.builder = builder;
        }

        @Override
        public ItemEntry toItemEntry() {
            return builder.build();
        }
    }

    private static ItemEntry.Builder manual(String combo, String english, String ukrainian) {
        return ItemEntry.builder("fencing_manual_" + combo).texture("fencing_manual").factory("epos:fencing_manual", combo)
                .stack(1).tab(CatalogTabs.EQUIPMENT_EPOS)
                .name("en_us", "Fencing Manual: " + english).name("uk_ua", "Фехтбух: " + ukrainian);
    }
}
