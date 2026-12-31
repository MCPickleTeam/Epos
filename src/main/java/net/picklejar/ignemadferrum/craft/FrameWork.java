package net.picklejar.ignemadferrum.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import org.jspecify.annotations.Nullable;

public final class FrameWork {
    public static final String LOOM = "hand_loom";
    public static final String HIDE_FRAME = "hide_frame";

    public record Work(String station, Item result, int count, int needs, int strokes) {
        static final Codec<Work> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("station").forGetter(Work::station),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("result").forGetter(Work::result),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Work::count),
                Codec.intRange(1, 64).optionalFieldOf("needs", 1).forGetter(Work::needs),
                Codec.intRange(1, 64).optionalFieldOf("strokes", 3).forGetter(Work::strokes)
        ).apply(instance, Work::new));
    }

    public static final class ReplaceItem extends LootModifier {
        static final MapCodec<ReplaceItem> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).and(instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("from").forGetter(modifier -> modifier.from),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("to").forGetter(modifier -> modifier.to))).apply(instance, ReplaceItem::new));
        private final Item from;
        private final Item to;

        ReplaceItem(LootItemCondition[] conditions, int priority, Item from, Item to) {
            super(conditions, priority);
            this.from = from;
            this.to = to;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            if (ModConfigs.getGameplay() != null && ModConfigs.getGameplay().isRawHides()) {
                loot.replaceAll(stack -> stack.is(from) ? new ItemStack(to, stack.getCount()) : stack);
            }
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return CODEC;
        }
    }

    public static final DataMapType<Item, Work> WORKS = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "frame_work"), Registries.ITEM, Work.CODEC).synced(Work.CODEC, true).build();
    public static final TagKey<Item> SCRAPERS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "scrapers"));
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkFrameBlockEntity>> ENTITY = ENTITIES.register("work_frame",
            () -> new BlockEntityType<>(WorkFrameBlockEntity::new,
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof WorkFrameBlock).collect(Collectors.toSet())));
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IgnemAdFerrum.MODID);

    private FrameWork() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        LOOT.register("replace_item", () -> ReplaceItem.CODEC);
        LOOT.register(modEventBus);
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(WORKS));
    }

    public static @Nullable Work of(ItemStack stack, String station) {
        Work work = stack.isEmpty() ? null : stack.typeHolder().getData(WORKS);
        return work != null && work.station().equals(station) ? work : null;
    }
}
