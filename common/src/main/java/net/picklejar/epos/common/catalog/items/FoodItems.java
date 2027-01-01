package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class FoodItems {
    private FoodItems() {
    }

    public enum Entry implements ItemDefinition {
        VENISON(ItemEntry.builder("venison").factory("epos:food", "3 0.3")
                .name("en_us", "Raw Venison").name("uk_ua", "Сира оленина")),
        COOKED_VENISON(ItemEntry.builder("cooked_venison").factory("epos:food", "8 0.8")
                .name("en_us", "Venison Steak").name("uk_ua", "Смажена оленина")),
        RYE_GRAIN(ItemEntry.builder("rye_grain").factory("epos:grain", "epos:rye")
                .name("en_us", "Rye Grain").name("uk_ua", "Зерно жита")),
        OAT_GRAIN(ItemEntry.builder("oat_grain").factory("epos:grain", "epos:oat")
                .name("en_us", "Oat Grain").name("uk_ua", "Зерно вівса"));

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
