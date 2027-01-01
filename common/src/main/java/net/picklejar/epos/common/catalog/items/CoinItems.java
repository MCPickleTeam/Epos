package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class CoinItems {
    private CoinItems() {
    }

    public enum Entry implements ItemDefinition {
        TERNUS_HELLER("Ternus Heller", "Тернуський гелер"),
        TERNUS_GROSCHEN("Ternus Groschen", "Тернуський гріш"),
        MOREMIAN_PARVUS("Moremian Parvus", "Моремський парвус"),
        MOREMIAN_DENAR("Moremian Denar", "Моремський денарій"),
        KAMERLAN_DENIER("Kamerlan Denier", "Камерланський деньє"),
        KAMERLAN_GROS("Kamerlan Gros", "Камерланський гро"),
        OTTORLAN_PFENNIG("Ottorlan Pfennig", "Отторланський пфеніг"),
        OTTORLAN_THALER("Ottorlan Thaler", "Отторланський таляр"),
        GRAVELUHN_RAPPEN("Graveluhn Rappen", "Гравелунський рапен"),
        GRAVELUHN_BATZEN("Graveluhn Batzen", "Гравелунський бацен"),
        IMPERIAL_DUCAT("Imperial Ducat", "Імперський дукат");

        private final String english;
        private final String ukrainian;

        Entry(String english, String ukrainian) {
            this.english = english;
            this.ukrainian = ukrainian;
        }

        @Override
        public ItemEntry toItemEntry() {
            return ItemEntry.builder(name().toLowerCase(java.util.Locale.ROOT)).kind("coin").name("en_us", english).name("uk_ua", ukrainian).build();
        }
    }
}
