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

    public static final Supplier<CreativeModeTab> STONE = tab("epos_stone_tab", "stone", "alabaster_polished", null);
    public static final Supplier<CreativeModeTab> WOOD = tab("epos_wood_tab", "wood", "aspen_planks", "epos_stone_tab");
    public static final Supplier<CreativeModeTab> NATURE = tab("epos_nature_tab", "nature", "lavender", "epos_wood_tab");
    public static final Supplier<CreativeModeTab> METALS = tab("epos_ores_tab", "ores", "raw_tin", "epos_nature_tab");
    public static final Supplier<CreativeModeTab> SMITHING = tab("epos_smithing_tab", "smithing", "smithing_anvil", "epos_ores_tab");
    public static final Supplier<CreativeModeTab> MATERIALS =
            tab("epos_ingredients_tab", "ingredients", "cordage", "epos_smithing_tab");
    public static final Supplier<CreativeModeTab> FOOD = tab("epos_food_tab", "food", "cattail_root", "epos_ingredients_tab");
    public static final Supplier<CreativeModeTab> WEAPONS =
            tab("epos_weapons_tab", "weapons", "iron_long_sword_blade", "epos_food_tab");
    public static final Supplier<CreativeModeTab> EQUIPMENT =
            tab("epos_equipment_tab", "equipment", "iron_mail_hauberk", "epos_weapons_tab");
    public static final Supplier<CreativeModeTab> TRAVEL = tab("epos_travel_tab", "travel", "map_scroll", "epos_equipment_tab");
    public static final Supplier<CreativeModeTab> CREATURES = tab("epos_creatures_tab", "creatures", "cancer_spawn_egg", "epos_travel_tab");

    private ModCreativeModeTabs() {
    }

    private static Supplier<CreativeModeTab> tab(String id, String title, String icon, String after) {
        return CREATIVE_MODE_TAB.register(id, () -> {
            CreativeModeTab.Builder builder = CreativeModeTab.builder()
                    .icon(() -> new ItemStack(BuiltInRegistries.ITEM.getValue(
                            Identifier.fromNamespaceAndPath(Epos.MODID, icon))))
                    .title(ensureComponent("creativetab.epos." + title));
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
