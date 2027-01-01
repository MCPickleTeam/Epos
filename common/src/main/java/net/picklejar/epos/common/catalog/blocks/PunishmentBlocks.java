package net.picklejar.epos.common.catalog.blocks;

import dev.theroer.datacraft.common.catalog.blocks.BlockDefinition;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.MineableTool;

public final class PunishmentBlocks {
    private PunishmentBlocks() {
    }

    public enum Entry implements BlockDefinition {
        PILLORY("pillory", "minecraft:oak_planks", 2.5F, MineableTool.AXE),
        SHACKLES("shackles", "minecraft:iron_bars", 3.0F, MineableTool.PICKAXE),
        HEADSMAN_BLOCK("headsman_block", "minecraft:oak_log", 2.5F, MineableTool.AXE);

        private final String id;
        private final String base;
        private final float hardness;
        private final MineableTool tool;

        Entry(String id, String base, float hardness, MineableTool tool) {
            this.id = id;
            this.base = base;
            this.hardness = hardness;
            this.tool = tool;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public BlockEntry toEntry() {
            return BlockEntry.builder(id).factory("epos:" + id).ownModel().baseBlock(base).strength(hardness, hardness * 2)
                    .mineableWith(tool).dropSelf().build();
        }
    }
}
