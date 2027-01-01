package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class SpawnEggItems {
    private SpawnEggItems() {
    }

    public enum Entry implements ItemDefinition {
        BANDIT_SPAWN_EGG(ItemEntry.builder("bandit_spawn_egg").factory("epos:npc_egg", "epos:bandit")
                .name("en_us", "Bandit Spawn Egg").name("uk_ua", "Яйце виклику бандита")),
        CANCER_SPAWN_EGG(ItemEntry.builder("cancer_spawn_egg").factory("epos:spawn_egg", "epos:cancer")
                .name("en_us", "Cancer Spawn Egg").name("uk_ua", "Яйце виклику жука-рака")),
        BOLOTNYK_SPAWN_EGG(ItemEntry.builder("bolotnyk_spawn_egg").factory("epos:spawn_egg", "epos:bolotnyk")
                .name("en_us", "Bog Lurker Spawn Egg").name("uk_ua", "Яйце виклику болотника")),
        BLINDLING_SPAWN_EGG(ItemEntry.builder("blindling_spawn_egg").factory("epos:spawn_egg", "epos:blindling")
                .name("en_us", "Blindling Spawn Egg").name("uk_ua", "Яйце виклику сліпця")),
        MOOSE_SPAWN_EGG(ItemEntry.builder("moose_spawn_egg").factory("epos:spawn_egg", "epos:moose")
                .name("en_us", "Moose Spawn Egg").name("uk_ua", "Яйце виклику лося")),
        REARER_SPAWN_EGG(ItemEntry.builder("rearer_spawn_egg").factory("epos:spawn_egg", "epos:rearer")
                .name("en_us", "Rearer Spawn Egg").name("uk_ua", "Яйце виклику дибуна")),
        BISON_SPAWN_EGG(ItemEntry.builder("bison_spawn_egg").factory("epos:spawn_egg", "epos:bison")
                .name("en_us", "Bison Spawn Egg").name("uk_ua", "Яйце виклику зубра")),
        DEER_SPAWN_EGG(ItemEntry.builder("deer_spawn_egg").factory("epos:spawn_egg", "epos:deer")
                .name("en_us", "Red Deer Spawn Egg").name("uk_ua", "Яйце виклику оленя")),
        CREATURE_SPAWN_EGG(ItemEntry.builder("creature_spawn_egg").factory("epos:creature_egg").hidden()
                .name("en_us", "Creature Spawn Egg").name("uk_ua", "Яйце виклику істоти"));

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
