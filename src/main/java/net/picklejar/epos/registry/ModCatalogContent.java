package net.picklejar.epos.registry;

import dev.theroer.datacraft.neoforge.registry.ItemTabs;
import net.picklejar.epos.smithing.ModularTools;
import java.util.Collection;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

import dev.theroer.datacraft.neoforge.registry.NeoForgeCatalogAdapter;
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.catalog.EposCatalogs;
import net.picklejar.epos.mixin.FireBlockInvoker;
import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.WorldgenSettings;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

public final class ModCatalogContent {
    private static final int WOOD_IGNITES = 5;
    private static final int WOOD_BURNS = 20;
    private static NeoForgeCatalogAdapter adapter;

    private ModCatalogContent() {}

    private static NeoForgeCatalogAdapter adapter() {
        if (adapter == null) {
            EposCatalogs.bootstrap();
            adapter = new NeoForgeCatalogAdapter(Epos.MODID);
            adapter.registerCatalogs();
            ItemTabs.byKind(ModularTools::tabKinds);
        }
        return adapter;
    }

    public static void register(IEventBus bus) {
        adapter().register(bus);
    }

    public static void registerWorldgen(IEventBus bus) {
        adapter().registerWorldgen(bus);
    }

    public static void registerWorldgen(IEventBus bus, Function<BlockEntry, WorldgenSettings> provider) {
        adapter().registerWorldgen(bus, provider);
    }

    public static void registerRuntimeData(IEventBus bus) {
        adapter().registerRuntimeData(bus);
    }

    public static void setFlammable() {
        FireBlockInvoker fire = (FireBlockInvoker) Blocks.FIRE;
        for (String namespace : BlockRegistry.namespaces()) {
            for (BlockEntry entry : BlockRegistry.allByNamespace(namespace)) {
                BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath(namespace, entry.id())).ifPresent(block -> {
                    BlockState base = BuiltInRegistries.BLOCK.getValue(Identifier.parse(entry.getBaseBlockId())).defaultBlockState();
                    FireBlock odds = (FireBlock) Blocks.FIRE;
                    boolean wooden = base.ignitedByLava() && odds.getBurnOdds(base) == 0;
                    int ignites = entry.flammabilityIgnition() != null ? entry.flammabilityIgnition() : wooden ? WOOD_IGNITES : odds.getIgniteOdds(base);
                    int burns = entry.flammabilityBurn() != null ? entry.flammabilityBurn() : wooden ? WOOD_BURNS : odds.getBurnOdds(base);
                    if (burns > 0) {
                        fire.epos$setFlammable(block, ignites, burns);
                    }
                });
            }
        }
    }

    public static void populateCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().identifier().getNamespace().equals(Epos.MODID)) {
            return;
        }
        adapter().populateTabs(event);
        event.removeIf(stack -> doublesVanillaOre(BuiltInRegistries.ITEM.getKey(stack.getItem())),
                CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
    }

    private static boolean doublesVanillaOre(Identifier id) {
        return id.getNamespace().equals(Epos.MODID) && id.getPath().endsWith("_ore")
                && BuiltInRegistries.ITEM.containsKey(Identifier.withDefaultNamespace(id.getPath()));
    }

    public static Supplier<Block> requireBlock(String id) {
        return adapter().block(id)
                .orElseThrow(() -> new IllegalStateException("Unknown catalog block id: " + id));
    }

    public static Supplier<Item> requireItem(String id) {
        return adapter().item(id)
                .orElseThrow(() -> new IllegalStateException("Unknown catalog item id: " + id));
    }

    public static Optional<Supplier<Block>> block(String id) {
        return adapter().block(id);
    }

    public static Optional<Supplier<Item>> item(String id) {
        return adapter().item(id);
    }

    public static Collection<Supplier<Block>> blocks() {
        return adapter().blocks();
    }

    public static Collection<Supplier<Item>> items() {
        return adapter().items();
    }
}
