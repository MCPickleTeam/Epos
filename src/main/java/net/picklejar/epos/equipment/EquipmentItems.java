package net.picklejar.epos.equipment;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.Locale;
import net.neoforged.bus.api.IEventBus;
import net.picklejar.epos.common.catalog.items.GearItems;
import net.picklejar.epos.common.catalog.items.GearSpec;

public final class EquipmentItems {
    private EquipmentItems() {
    }

    public static void register(IEventBus modEventBus) {
        ItemFactories.register(GearItems.FACTORY, (entry, properties) -> {
            GearSpec gear = (GearSpec) entry.extras().payload();
            EquipmentSlotKind kind = EquipmentSlotKind.valueOf(gear.slot().toUpperCase(Locale.ROOT));
            return new EquipmentItem(properties, kind, new EquipmentItem.Stats(gear.warmth(), gear.weight()));
        });
    }
}
