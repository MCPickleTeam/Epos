package net.picklejar.ignemadferrum.wood;

import net.picklejar.ignemadferrum.guide.Guide;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import org.jspecify.annotations.Nullable;

public final class Woodwork {
    public record Chop(Item result, int min, int max) {
        static final Codec<Chop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("result").forGetter(Chop::result),
                Codec.intRange(0, 64).fieldOf("min").forGetter(Chop::min),
                Codec.intRange(1, 64).fieldOf("max").forGetter(Chop::max)
        ).apply(instance, Chop::new));

        ItemStack roll(RandomSource random) {
            return new ItemStack(result, random.nextIntBetweenInclusive(Math.min(min, max), max));
        }
    }

    public static final DataMapType<Item, Chop> CHOPS_INTO = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "chops_into"), Registries.ITEM, Chop.CODEC).synced(Chop.CODEC, true).build();
    public static final DataMapType<Block, Block> HEWS_INTO = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "hews_into"), Registries.BLOCK, BuiltInRegistries.BLOCK.byNameCodec())
            .synced(BuiltInRegistries.BLOCK.byNameCodec(), true).build();
    public static final DataMapType<Block, Chop> BARK = DataMapType.builder(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bark"), Registries.BLOCK, Chop.CODEC).synced(Chop.CODEC, true).build();
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChoppingBlockEntity>> CHOPPING_ENTITY =
            BLOCK_ENTITIES.register("chopping_block", () -> new BlockEntityType<>(ChoppingBlockEntity::new,
                    BuiltInRegistries.BLOCK.stream().filter(block -> block instanceof ChoppingBlock).collect(Collectors.toSet())));

    private static final TagKey<Block> STRIPPED_LOGS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "stripped_logs"));

    private Woodwork() {
    }

    public static void knock(ServerLevel level, BlockPos pos, float strength) {
        float pitch = 1.35F + 0.25F * level.getRandom().nextFloat();
        level.playSound(null, pos, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.BLOCKS, 0.22F * strength, pitch);
        level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, strength, 0.55F + 0.1F * level.getRandom().nextFloat());
    }

    public static void register(IEventBus modEventBus) {
        BlockFactories.register("epos:chopping_block", (entry, properties) -> new ChoppingBlock(properties));
        BlockFactories.register("epos:firewood", (entry, properties) -> new FirewoodBlock(properties));
        BLOCK_ENTITIES.register(modEventBus);
        BuiltInRegistries.ITEM.addAlias(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "firewood"),
                Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "oak_firewood"));
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> {
            event.register(CHOPS_INTO);
            event.register(HEWS_INTO);
            event.register(BARK);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BlockToolModificationEvent event) -> {
            if (event.getItemAbility() == ItemAbilities.AXE_STRIP) {
                BlockState hewn = hewn(event.getState(), event.getLevel(), event.getPos());
                if (hewn != null) {
                    event.setFinalState(hewn);
                    if (!event.isSimulated() && event.getPlayer() instanceof ServerPlayer player) {
                        Guide.did(player, "hewn");
                    }
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BlockToolModificationEvent event) -> {
            if (event.getItemAbility() == ItemAbilities.AXE_STRIP && !event.isSimulated() && event.getFinalState() != null
                    && event.getLevel() instanceof ServerLevel level && AxeItem.getAxeStrippingState(event.getState()) != null) {
                Direction face = event.getContext().getClickedFace();
                shed(event.getState().getBlock(), level.getRandom()).ifPresent(bark -> Block.popResourceFromFace(level, event.getPos(), face, bark));
            }
        });
    }

    public static @Nullable Chop chop(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Chop own = stack.typeHolder().getData(CHOPS_INTO);
        if (own != null || !stack.is(ItemTags.LOGS)) {
            return own;
        }
        Item split = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "oak_firewood"));
        return new Chop(split, 4, 4);
    }

    public static Optional<ItemStack> shed(Block log, RandomSource random) {
        return Optional.ofNullable(log.builtInRegistryHolder().getData(BARK)).map(bark -> bark.roll(random)).filter(bark -> !bark.isEmpty());
    }

    public static boolean isAxe(ItemStack stack) {
        return stack.canPerformAction(ItemAbilities.AXE_STRIP);
    }

    public static boolean hews(UseOnContext context) {
        return isAxe(context.getItemInHand()) && context.getLevel().getBlockState(context.getClickedPos())
                .getToolModifiedState(context, ItemAbilities.AXE_STRIP, true) != null;
    }

    private static @Nullable BlockState hewn(BlockState state, BlockGetter level, BlockPos pos) {
        Block own = state.typeHolder().getData(HEWS_INTO);
        Block block = own == null && state.is(STRIPPED_LOGS)
                ? BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "oak_chopping_block")) : own;
        if (block == null || state.hasProperty(RotatedPillarBlock.AXIS) && state.getValue(RotatedPillarBlock.AXIS) != Direction.Axis.Y) {
            return null;
        }
        for (Direction side : Direction.values()) {
            if (level.getBlockState(pos.relative(side)).is(BlockTags.LOGS)) {
                return null;
            }
        }
        return block.defaultBlockState();
    }
}
