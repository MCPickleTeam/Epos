package net.picklejar.epos.common.catalog.blocks;

import net.picklejar.epos.common.catalog.items.RawOreItems;
import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.catalog.blocks.BlockPresets;
import dev.theroer.datacraft.common.spec.BlockEntry;

public final class StorageBlocks {
    private StorageBlocks() {
    }

    public enum Entry implements BlockDefinition {
        RAW_TIN_BLOCK("raw_tin_block", RawOreItems.Entry.RAW_TIN),
        RAW_SILVER_BLOCK("raw_silver_block", RawOreItems.Entry.RAW_SILVER);

        private final String id;
        private final RawOreItems.Entry ingredient;

        Entry(String id, RawOreItems.Entry ingredient) {
            this.id = id;
            this.ingredient = ingredient;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockPresets.storage(id, ingredient.id())
                    .build();
        }
    }
}
