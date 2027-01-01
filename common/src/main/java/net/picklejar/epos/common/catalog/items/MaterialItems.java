package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.catalog.items.RecipePresets;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.util.List;

public final class MaterialItems {
    private MaterialItems() {
    }

    public enum Entry implements ItemDefinition {
        POTASH(ItemEntry.builder("potash")
                .name("en_us", "Potash").name("uk_ua", "Поташ")),
        STRAW_CLOTH(ItemEntry.builder("straw_cloth")
                .recipe(RecipePresets.shaped("straw_cloth", 1, List.of("TT", "TT"), 'T', "fiber_twine"))
                .name("en_us", "Woven Straw Cloth").name("uk_ua", "Плетена солом'яна тканина")),
        LINEN_CLOTH(ItemEntry.builder("linen_cloth")
                .name("en_us", "Linen Cloth").name("uk_ua", "Полотно")),
        WOOL_CLOTH(ItemEntry.builder("wool_cloth")
                .name("en_us", "Woollen Cloth").name("uk_ua", "Сукно")),
        RAW_HIDE(ItemEntry.builder("raw_hide")
                .name("en_us", "Raw Hide").name("uk_ua", "Сира шкура")),
        SCRAPED_HIDE(ItemEntry.builder("scraped_hide")
                .name("en_us", "Scraped Hide").name("uk_ua", "Вишкрябана шкура")),
        SOAKED_HIDE(ItemEntry.builder("soaked_hide")
                .name("en_us", "Soaked Hide").name("uk_ua", "Вимочена шкура")),
        LOOSENED_HIDE(ItemEntry.builder("loosened_hide")
                .name("en_us", "Dehaired Hide").name("uk_ua", "Шкура без шерсті")),
        WET_LEATHER(ItemEntry.builder("wet_leather")
                .name("en_us", "Wet Leather").name("uk_ua", "Мокра шкіра")),
        STIFF_LEATHER(ItemEntry.builder("stiff_leather")
                .name("en_us", "Stiff Leather").name("uk_ua", "Задубіла шкіра")),
        STRAW_SHEAF(ItemEntry.builder("straw_sheaf")
                .recipe(RecipePresets.shaped("straw_sheaf", 1, List.of("FFF"), 'F', "dried_fiber"))
                .name("en_us", "Straw Sheaf").name("uk_ua", "Пучок соломи"));

        private final ItemEntry.Builder builder;

        Entry(ItemEntry.Builder builder) {
            this.builder = builder;
        }

        @Override
        public ItemEntry toItemEntry() {
            return builder.build();
        }
    }
}
