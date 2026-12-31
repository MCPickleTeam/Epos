package net.picklejar.epos.entity.creature;

import java.util.Comparator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.ModEntities;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;

public final class CreatureEggs {
    private static final Identifier EGG = Identifier.fromNamespaceAndPath(Epos.MODID, "creature_spawn_egg");
    private static final Identifier TAB = Identifier.fromNamespaceAndPath(Epos.MODID, "epos_creatures_tab");

    private CreatureEggs() {
    }

    public static void register(IEventBus modEventBus) {
        ItemFactories.register("epos:creature_egg", (entry, properties) -> new SpawnEggItem(properties));
        modEventBus.addListener(CreatureEggs::fill);
    }

    private static void fill(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().identifier().equals(TAB)) {
            return;
        }
        event.getParameters().holders().lookupOrThrow(CreatureKind.REGISTRY).listElements()
                .filter(kind -> !kind.value().template() && !BuiltInRegistries.ENTITY_TYPE.containsKey(kind.key().identifier()))
                .sorted(Comparator.comparing(kind -> kind.key().identifier()))
                .forEach(kind -> event.accept(egg(kind.key().identifier(), kind.value())));
    }

    public static ItemStack egg(Identifier id, CreatureKind kind) {
        Item item = BuiltInRegistries.ITEM.getValue(EGG);
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = new CompoundTag();
        tag.putString("creature", id.toString());
        stack.set(DataComponents.ENTITY_DATA, TypedEntityData.of(ModEntities.CREATURE.get(), tag));
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.epos.creature_spawn_egg.of", Creature.nameOf(id)));
        kind.eggModel().ifPresent(model -> stack.set(DataComponents.ITEM_MODEL, model));
        return stack;
    }
}
