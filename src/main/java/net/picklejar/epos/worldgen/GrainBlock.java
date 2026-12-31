package net.picklejar.epos.worldgen;

import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

public final class GrainBlock extends CropBlock {
    private GrainBlock(Properties properties) {
        super(properties);
    }

    public static void register() {
        BlockFactories.register("epos:grain_crop", (entry, properties) -> new GrainBlock(ripening(properties)));
        ItemFactories.register("epos:grain", (entry, properties) -> new BlockItem(
                BuiltInRegistries.BLOCK.getValue(Identifier.parse((String) entry.extras().payload())), properties));
    }

    private static Properties ripening(Properties properties) {
        return properties.noCollision().noOcclusion().randomTicks().instabreak().sound(SoundType.CROP)
                .mapColor(state -> state.getValue(AGE) >= 6 ? MapColor.COLOR_YELLOW : MapColor.PLANT)
                .pushReaction(PushReaction.DESTROY);
    }

    @Override
    protected ItemLike getBaseSeedId() {
        return BuiltInRegistries.ITEM.getValue(BuiltInRegistries.BLOCK.getKey(this).withSuffix("_grain"));
    }
}
