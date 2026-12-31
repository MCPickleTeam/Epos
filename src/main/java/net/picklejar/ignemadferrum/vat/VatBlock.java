package net.picklejar.ignemadferrum.vat;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.picklejar.ignemadferrum.item.Carrying;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.picklejar.ignemadferrum.smithing.TongsItem;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

public class VatBlock extends BaseEntityBlock {
    public static final MapCodec<VatBlock> CODEC = simpleCodec(VatBlock::new);
    public static final BooleanProperty CLOSED = BooleanProperty.create("closed");
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.AXIS;
    private static final int QUENCH = FluidType.BUCKET_VOLUME / 3;
    private static final Map<Direction.Axis, VoxelShape> SHAPES = Map.of(Direction.Axis.Y, Block.column(14, 0, 16),
            Direction.Axis.X, Block.box(0, 1, 1, 16, 15, 15), Direction.Axis.Z, Block.box(1, 1, 0, 15, 15, 16));

    public VatBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(CLOSED, false).setValue(SEALED, false).setValue(AXIS, Direction.Axis.Y));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CLOSED, SEALED, AXIS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockItemStateProperties kept = context.getItemInHand().getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        if (!Boolean.TRUE.equals(kept.get(SEALED))) {
            return defaultBlockState();
        }
        Direction.Axis against = context.getClickedFace().getAxis();
        return defaultBlockState().setValue(AXIS, against == Direction.Axis.Y && context.isSecondaryUseActive()
                ? context.getHorizontalDirection().getAxis() : against);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return RotatedPillarBlock.rotatePillar(state, rotation);
    }

    public static boolean filled(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof VatBlock && stack.has(DataComponents.BLOCK_ENTITY_DATA);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(AXIS));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VatBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server && state.getValue(CLOSED)
                ? createTickerHelper(type, Vats.VAT_ENTITY.get(), (any, pos, now, vat) -> VatBlockEntity.serverTick(server, pos, now, vat)) : null;
    }

    public static boolean stirs(Level level, BlockPos pos, ItemStack stack) {
        return stack.is(Vats.STIRS) && level.getBlockEntity(pos) instanceof VatBlockEntity vat && !vat.closed() && !vat.liquid().isEmpty();
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof VatBlockEntity vat)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        ItemStack tongs = TongsItem.in(player, stack);
        if (tongs != null && !TongsItem.held(tongs).isEmpty()) {
            return quench(level, pos, player, vat, tongs);
        }
        if (vat.closed() && !state.getValue(SEALED) && seals(stack)) {
            return seal(level, pos, state, player, hand, vat);
        }
        boolean stirs = stirs(level, pos, stack);
        boolean pours = !stirs && Vats.holdsLiquid(stack);
        if (!stirs && !pours && !Vats.soaks(level, stack)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (vat.closed()) {
            player.sendOverlayMessage(Component.translatable(state.getValue(SEALED) ? "vat.epos.sealed" : "vat.epos.closed"));
        } else if (stirs) {
            player.sendOverlayMessage(vat.stir(server));
        } else if (pours ? FluidUtil.interactWithFluidHandler(player, hand, pos, vat.tank(), null) : vat.put(stack)) {
            if (!pours) {
                level.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.3F, 1.3F);
            }
            player.sendOverlayMessage(vat.tell());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof VatBlockEntity vat)) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player.isSecondaryUseActive() && state.getValue(AXIS).isHorizontal()) {
            level.setBlockAndUpdate(pos, state.setValue(AXIS, Direction.Axis.Y));
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 0.7F);
        } else if (player.isSecondaryUseActive()) {
            level.setBlockAndUpdate(pos, state.cycle(CLOSED).setValue(SEALED, false));
            level.playSound(null, pos, state.getValue(CLOSED) ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.6F, 0.9F);
        } else if (!vat.closed()) {
            ItemStack taken = vat.take();
            if (!taken.isEmpty()) {
                player.getInventory().placeItemBackInInventory(taken);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.3F, 1.1F);
                return InteractionResult.SUCCESS;
            }
        }
        player.sendOverlayMessage(vat.tell());
        return InteractionResult.SUCCESS;
    }

    private static boolean seals(ItemStack stack) {
        return stack.getItem() instanceof BucketItem bucket && bucket.content.defaultFluidState().is(Vats.SEALS);
    }

    private static InteractionResult seal(Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand, VatBlockEntity vat) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!vat.empty()) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, new ItemStack(Items.BUCKET)));
            level.setBlockAndUpdate(pos, state.setValue(SEALED, true));
            level.playSound(null, pos, SoundEvents.HONEY_BLOCK_PLACE, SoundSource.BLOCKS, 0.8F, 0.7F);
        }
        player.sendOverlayMessage(Component.translatable(vat.empty() ? "vat.epos.empty" : "vat.epos.sealed"));
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult quench(Level level, BlockPos pos, Player player, VatBlockEntity vat, ItemStack tongs) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        if (vat.closed()) {
            player.sendOverlayMessage(Component.translatable("vat.epos.closed"));
        } else if (!vat.liquid().is(FluidTags.WATER)) {
            player.sendOverlayMessage(Component.translatable("vat.epos.no_water"));
        } else {
            float left = TongsItem.dip(server, pos, tongs);
            if (server.getRandom().nextFloat() < left) {
                vat.spend(QUENCH);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (state.getValue(CLOSED) && params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof VatBlockEntity vat && !vat.empty()) {
            drops.stream().filter(drop -> drop.is(asItem())).findFirst().ifPresent(drop -> {
                Carrying.pack(drop, vat, params.getLevel().registryAccess());
                drop.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(CLOSED, true).with(SEALED, state.getValue(SEALED)));
            });
        }
        return drops;
    }
}
