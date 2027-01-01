package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class BookItems {
    private BookItems() {
    }

    public enum Entry implements ItemDefinition {
        FENCING_MANUAL_COUNTER_CUT(manual("counter_cut", "Counter Cut", "зустрічний розтин")),
        FENCING_MANUAL_SMASH(manual("smash", "Smash", "розмашний удар")),
        FENCING_MANUAL_FALSE_EDGE(manual("false_edge", "False Edge", "фальшиве лезо")),
        FENCING_MANUAL_STRONG_EDGE(manual("strong_edge", "Strong Edge", "сильне лезо")),
        COMMONER_SURVIVAL(ItemEntry.builder("commoner_survival").factory("epos:info_book").stack(1)
                .name("en_us", "Commoner's Survival").name("uk_ua", "Виживання простолюдина")),
        FIRE_TO_METAL_1(ItemEntry.builder("fire_to_metal_1").factory("epos:info_book").stack(1)
                .name("en_us", "From Fire to Metal, Volume I").name("uk_ua", "З вогню й до металу. Том I")),
        LORE_BOOK(ItemEntry.builder("lore_book").factory("epos:lore_book").stack(1)
                .name("en_us", "Chronicle of Terrumbra").name("uk_ua", "Хроніки Терумбри")),
        MAP_SCROLL(ItemEntry.builder("map_scroll").factory("epos:map_scroll").hidden().stack(16)
                .name("en_us", "Map Scroll").name("uk_ua", "Свиток-мапа")),
        BLUEPRINT(ItemEntry.builder("blueprint").texture("map_scroll").factory("epos:blueprint").stack(1)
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
                .stack(1)
                .name("en_us", "Fencing Manual: " + english).name("uk_ua", "Фехтбух: " + ukrainian);
    }
}
