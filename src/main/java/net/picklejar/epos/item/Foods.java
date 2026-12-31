package net.picklejar.epos.item;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

public final class Foods {
    private Foods() {
    }

    public static void register() {
        ItemFactories.register("epos:food", (entry, properties) -> {
            String[] values = ((String) entry.extras().payload()).split(" ");
            return new Item(properties.food(new FoodProperties.Builder().nutrition(Integer.parseInt(values[0]))
                    .saturationModifier(Float.parseFloat(values[1])).build()));
        });
    }
}
