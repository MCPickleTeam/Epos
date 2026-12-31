package net.picklejar.ignemadferrum.fire;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import io.netty.buffer.ByteBuf;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.InteractionTimer;

public final class Hearths {
    public record Fuel(String what, int size, int burnTicks, boolean loose) {
        public static final StreamCodec<ByteBuf, Fuel> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Fuel::what,
                ByteBufCodecs.VAR_INT, Fuel::size, ByteBufCodecs.VAR_INT, Fuel::burnTicks, ByteBufCodecs.BOOL, Fuel::loose, Fuel::new);

        boolean matches(ItemStack stack) {
            return what.startsWith("#")
                    ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(what.substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(what);
        }
    }

    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, IgnemAdFerrum.MODID);
    public static final Supplier<net.minecraft.core.component.DataComponentType<Integer>> DONENESS =
            COMPONENTS.registerComponentType("doneness", builder -> builder.persistent(com.mojang.serialization.Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    public static final Supplier<BlockEntityType<HearthBlockEntity>> HEARTH_ENTITY =
            ENTITIES.register("hearth", () -> new BlockEntityType<>(HearthBlockEntity::new, Set.of(block("brushwood"))));
    public static final Supplier<BlockEntityType<EmberBlockEntity>> EMBER_ENTITY =
            ENTITIES.register("ember", () -> new BlockEntityType<>(EmberBlockEntity::new, Set.of(block("ember"))));
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, IgnemAdFerrum.MODID);
    public static final Supplier<SimpleParticleType> SPARK = PARTICLES.register("spark", () -> new SimpleParticleType(false));
    public static final DataMapType<Block, Block> SCORCHES_INTO = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "scorches_into"), Registries.BLOCK, BuiltInRegistries.BLOCK.byNameCodec()).build();
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    public static final Supplier<AttachmentType<BlockState>> FALLING_WOOD = ATTACHMENTS.register("falling_wood",
            () -> AttachmentType.builder(() -> EmberBlockEntity.usual(1)).serialize(BlockState.CODEC.fieldOf("wood"))
                    .sync(ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY)).build());
    public static final Supplier<AttachmentType<Long>> SKY_RESTS = ATTACHMENTS.register("sky_rests",
            () -> AttachmentType.builder(() -> 0L).serialize(com.mojang.serialization.Codec.LONG.fieldOf("until")).build());
    public static final Supplier<SimpleParticleType> CINDER = PARTICLES.register("cinder", () -> new SimpleParticleType(false));
    public static final Supplier<SimpleParticleType> SOOT = PARTICLES.register("soot", () -> new SimpleParticleType(true));
    private static volatile List<Fuel> fuels = List.of();
    private static final int EMBER_LIGHT = 5;
    private static final int SMOULDER_LIGHT = 8;
    private static final int TORCH_LIGHT = 14;
    private static final int MOST_ASH = 2;

    private Hearths() {
    }

    public static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, id));
    }

    public static BlockState ashes(RandomSource random) {
        return ((HeapBlock) block("ash_layer")).heaped(1 + random.nextInt(MOST_ASH));
    }

    public static boolean lights(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.FIRESTARTER_LIGHT) || stack.is(ItemTags.CREEPER_IGNITERS);
    }

    public static void registerFactories() {
        BlockFactories.register("epos:hearth", (entry, properties) -> new HearthBlock(properties.noOcclusion().lightLevel(state -> state.getValue(HearthBlock.LIT) ? ModConfigs.getInstall().getHearthLight() : state.getValue(HearthBlock.EMBERS) ? EMBER_LIGHT : 0)));
        BlockFactories.register("epos:ash_layer", (entry, properties) -> new HeapBlock(() -> item("ash"), properties.replaceable().noOcclusion().sound(SoundType.SNOW)));
        BlockFactories.register("epos:charcoal_pile", (entry, properties) -> new CharcoalPileBlock(properties.noOcclusion().sound(SoundType.GRAVEL)));
        BlockFactories.register("epos:ember", (entry, properties) -> new EmberBlock(properties.noOcclusion().sound(SoundType.WOOD).lightLevel(state -> switch (state.getValue(EmberBlock.STAGE)) {
            case SMOKE -> EMBER_LIGHT;
            case SMOULDER, COOLING -> SMOULDER_LIGHT;
            case HOT -> TORCH_LIGHT;
            case CHARRED -> 0;
        })));
        BlockFactories.register("epos:scorched_grass", (entry, properties) -> new ScorchedGrassBlock(properties.sound(SoundType.GRASS)));
        ItemFactories.register("epos:fire_drill", (entry, properties) -> new FireDrillItem(properties));
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
        COMPONENTS.register(modEventBus);
        PARTICLES.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> {
            event.register(SCORCHES_INTO);
            event.register(Charring.MAP);
        });
        NeoForge.EVENT_BUS.addListener(Burning::onLight);
        NeoForge.EVENT_BUS.addListener(Burning::onStrike);
        NeoForge.EVENT_BUS.addListener(Tumble::onLeave);
        NeoForge.EVENT_BUS.addListener(Scorch::onTick);
        NeoForge.EVENT_BUS.addListener(FireWeather::onTick);
        InteractionTimer.CUSTOM_COMPLETIONS.add(Burning::kindled);
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hearth_fuel"), new Loader()));
    }

    public static List<Fuel> fuels() {
        return fuels;
    }

    public static void fuels(List<Fuel> found) {
        fuels = List.copyOf(found);
    }

    public static Fuel fuel(ItemStack stack) {
        for (Fuel fuel : fuels) {
            if (fuel.matches(stack)) {
                return fuel;
            }
        }
        return null;
    }

    static final class Loader extends SimplePreparableReloadListener<List<Fuel>> {
        @Override
        protected List<Fuel> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Fuel> found = new ArrayList<>();
            resources.listResources("iaf_hearth/fuel", path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int size = json.has("size") ? json.get("size").getAsInt() : 1;
                    int burn = json.has("burn_seconds") ? json.get("burn_seconds").getAsInt() * 20 : 600;
                    boolean loose = json.has("loose") && json.get("loose").getAsBoolean();
                    JsonElement items = json.get("items");
                    if (items.isJsonArray()) {
                        items.getAsJsonArray().forEach(one -> found.add(new Fuel(one.getAsString(), size, burn, loose)));
                    } else {
                        found.add(new Fuel(items.getAsString(), size, burn, loose));
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad hearth fuel " + file + ": " + exception.getMessage());
                }
            });
            found.sort((a, b) -> Boolean.compare(a.what().startsWith("#"), b.what().startsWith("#")));
            return found;
        }

        @Override
        protected void apply(List<Fuel> loaded, ResourceManager resources, ProfilerFiller profiler) {
            fuels = List.copyOf(loaded);
        }
    }
}
