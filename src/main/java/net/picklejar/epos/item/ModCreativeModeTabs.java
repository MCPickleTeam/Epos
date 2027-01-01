package net.picklejar.epos.item;

import java.util.Objects;
import java.util.function.Supplier;
import javax.annotation.Nonnull;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;

public final class ModCreativeModeTabs {
    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TAB =
            DeferredRegister.create(Objects.requireNonNull(Registries.CREATIVE_MODE_TAB), Epos.MODID);

    public static final Supplier<CreativeModeTab> BUILDING = tab("building_blocks", "red_slate_bricks", null);
    public static final Supplier<CreativeModeTab> COLORED = tab("colored_blocks", "red_wool_stairs", "building_blocks");
    public static final Supplier<CreativeModeTab> NATURAL = tab("natural_blocks", "scorched_grass", "colored_blocks");
    public static final Supplier<CreativeModeTab> FUNCTIONAL = tab("functional_blocks", "assembly_bench", "natural_blocks");
    public static final Supplier<CreativeModeTab> TOOLS = tab("tools_and_utilities", "stone_hammer", "functional_blocks");
    public static final Supplier<CreativeModeTab> COMBAT = tab("combat", "iron_helmet", "tools_and_utilities");
    public static final Supplier<CreativeModeTab> FOOD = tab("food_and_drinks", "raspberries", "combat");
    public static final Supplier<CreativeModeTab> INGREDIENTS = tab("ingredients", "bronze_ingot", "food_and_drinks");
    public static final Supplier<CreativeModeTab> EGGS = tab("spawn_eggs", "deer_spawn_egg", "ingredients");

    private ModCreativeModeTabs() {
    }

    private static Supplier<CreativeModeTab> tab(String id, String icon, String after) {
        return CREATIVE_MODE_TAB.register(id, () -> {
            CreativeModeTab.Builder builder = CreativeModeTab.builder()
                    .icon(() -> new ItemStack(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath(Epos.MODID, icon))))
                    .title(ensureComponent("creativetab.epos." + id));
            if (after != null) {
                builder.withTabsBefore(Identifier.fromNamespaceAndPath(Epos.MODID, after));
            }
            return builder.build();
        });
    }

    public static boolean is(ResourceKey<CreativeModeTab> key, String id) {
        return key.identifier().equals(Identifier.fromNamespaceAndPath(Epos.MODID, id));
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TAB.register(Objects.requireNonNull(eventBus));
    }

    private static @Nonnull Component ensureComponent(@Nonnull String key) {
        return Objects.requireNonNull(Component.translatable(key));
    }
}
