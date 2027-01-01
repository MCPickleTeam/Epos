package net.picklejar.epos.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.stream.Collectors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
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
import net.picklejar.epos.Epos;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.settings.Features;
import org.jspecify.annotations.Nullable;

public final class FrameWork {
    public static final String LOOM = "hand_loom";
    public static final String HIDE_FRAME = "hide_frame";

    public enum Way implements StringRepresentable {
        SCRAPE,
        DRY,
        KNEAD;

        static final Codec<Way> CODEC = StringRepresentable.fromEnum(Way::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<String> WHEN = Codec.STRING.validate(when -> Features.known(when) ? DataResult.success(when)
            : DataResult.error(() -> "No such feature: " + when));

    public record Work(String station, Item result, int count, int needs, int strokes, Way way, int seconds, String when) {
        static final Codec<Work> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("station").forGetter(Work::station),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("result").forGetter(Work::result),
                Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Work::count),
                Codec.intRange(1, 64).optionalFieldOf("needs", 1).forGetter(Work::needs),
                Codec.intRange(1, 64).optionalFieldOf("strokes", 3).forGetter(Work::strokes),
                Way.CODEC.optionalFieldOf("way", Way.SCRAPE).forGetter(Work::way),
                Codec.intRange(0, 100000).optionalFieldOf("seconds", 0).forGetter(Work::seconds),
                WHEN.optionalFieldOf("when", "").forGetter(Work::when)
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
            Identifier.fromNamespaceAndPath(Epos.MODID, "frame_work"), Registries.ITEM, Work.CODEC).synced(Work.CODEC, true).build();
    public static final TagKey<Item> SCRAPERS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(Epos.MODID, "scrapers"));
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Epos.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkFrameBlockEntity>> ENTITY = ENTITIES.register("work_frame",
            () -> new BlockEntityType<>(WorkFrameBlockEntity::new,
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof WorkFrameBlock).collect(Collectors.toSet())));
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, Epos.MODID);

    private FrameWork() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        LOOT.register("replace_item", () -> ReplaceItem.CODEC);
        LOOT.register(modEventBus);
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(WORKS));
    }

    public static @Nullable Work of(ItemStack stack, String station) {
        Work work = any(stack, station);
        return work != null && Features.allows(work.when()) ? work : null;
    }

    static @Nullable Work any(ItemStack stack, String station) {
        Work work = stack.isEmpty() ? null : stack.typeHolder().getData(WORKS);
        return work != null && work.station().equals(station) ? work : null;
    }
}
