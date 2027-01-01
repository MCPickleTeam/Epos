package net.picklejar.epos.craft;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.epos.guide.Guide;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;
import net.picklejar.epos.wood.Woodwork;
import org.jspecify.annotations.Nullable;

public class WorkFrameBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    private static final VoxelShape ALONG_X = Block.box(0, 0, 5, 16, 16, 11);
    private static final VoxelShape ALONG_Z = Block.box(5, 0, 0, 11, 16, 16);
    private static final double HIDE_XP = 8.0;
    private static final int CAREFUL_WEAR = 4;
    private final String station;
    private final MapCodec<WorkFrameBlock> codec;

    public WorkFrameBlock(String station, Properties properties) {
        super(properties.noOcclusion());
        this.station = station;
        codec = RecordCodecBuilder.mapCodec(instance -> instance.group(Codec.STRING.fieldOf("station").forGetter(WorkFrameBlock::station),
                propertiesCodec()).apply(instance, WorkFrameBlock::new));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, 0));
    }

    public String station() {
        return station;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STAGE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkFrameBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && station.equals(FrameWork.HIDE_FRAME) && state.getValue(STAGE) > 0
                ? createTickerHelper(type, FrameWork.ENTITY.get(), WorkFrameBlockEntity::serverTick) : null;
    }

    public static boolean ready(Level level, BlockPos pos, ItemStack tool) {
        return level.getBlockState(pos).getBlock() instanceof WorkFrameBlock frame
                && level.getBlockEntity(pos) instanceof WorkFrameBlockEntity entity && entity.full()
                && switch (entity.way()) {
                    case null -> true;
                    case SCRAPE -> tool.is(FrameWork.SCRAPERS) || Woodwork.isAxe(tool);
                    case DRY -> false;
                    case KNEAD -> tool.isEmpty();
                };
    }

    public static boolean scrapes(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof WorkFrameBlock frame && frame.station.equals(FrameWork.HIDE_FRAME);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkFrameBlockEntity frame)) {
            return InteractionResult.PASS;
        }
        if (!stack.isEmpty() && !player.isSecondaryUseActive() && ready(level, pos, stack)) {
            boolean wears = true;
            if (scrapes(level, pos)) {
                wears = scrape(level, pos, frame, player, stack);
            } else {
                stroke(level, pos, frame, player);
            }
            if (wears && !level.isClientSide() && stack.isDamageableItem()) {
                stack.hurtAndBreak(1, player, hand);
            }
            return InteractionResult.SUCCESS;
        }
        if (!frame.takes(stack)) {
            if (frame.held().isEmpty() && FrameWork.any(stack, station) != null && FrameWork.of(stack, station) == null) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("frame.epos.soak_first"));
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            int moved = Math.min(stack.getCount(), FrameWork.of(stack, station).needs() - frame.held().getCount());
            frame.set(stack.copyWithCount(frame.held().getCount() + moved), 0);
            stack.consume(moved, player);
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkFrameBlockEntity frame) || frame.held().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!player.isSecondaryUseActive() && frame.way() == FrameWork.Way.KNEAD) {
            if (!player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            scrape(level, pos, frame, player, ItemStack.EMPTY);
        } else if (!player.isSecondaryUseActive() && frame.way() == FrameWork.Way.DRY) {
            if (!level.isClientSide()) {
                int left = frame.dryingLeft() / 20;
                player.sendOverlayMessage(Component.translatable("frame.epos.drying", String.format(java.util.Locale.ROOT, "%d:%02d", left / 60, left % 60)));
            }
        } else if (!player.isSecondaryUseActive() && ready(level, pos, ItemStack.EMPTY)) {
            stroke(level, pos, frame, player);
        } else if (!level.isClientSide()) {
            ItemStack held = frame.released();
            frame.set(ItemStack.EMPTY, 0);
            player.getInventory().placeItemBackInInventory(held);
            level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }

    private boolean scrape(Level level, BlockPos pos, WorkFrameBlockEntity frame, Player player, ItemStack tool) {
        if (level.isClientSide()) {
            return false;
        }
        if (frame.hide() == null) {
            frame.set(frame.held(), 0);
        }
        HidePatches hide = frame.hide();
        int became = hide.scrape(looked(hide, level.getBlockState(pos), pos, player), Woodwork.isAxe(tool));
        if (became < 0) {
            return false;
        }
        level.playSound(null, pos, switch (became) {
            case HidePatches.THIN -> SoundEvents.WOOL_HIT;
            case HidePatches.CUT -> SoundEvents.SHEEP_SHEAR;
            default -> frame.way() == FrameWork.Way.KNEAD ? SoundEvents.WOOL_PLACE : SoundEvents.AXE_STRIP;
        }, SoundSource.BLOCKS, 0.8F, 0.9F + 0.2F * level.getRandom().nextFloat());
        if (became == HidePatches.CLEAN) {
            Skills.gain(player, Skill.CRAFTSMANSHIP, HIDE_XP / hide.size());
        }
        if (hide.clean()) {
            boolean kneaded = frame.way() == FrameWork.Way.KNEAD;
            ItemStack made = frame.made(Skills.level(player, Skill.CRAFTSMANSHIP));
            frame.set(ItemStack.EMPTY, 0);
            Block.popResource(level, pos, made);
            Guide.did(player, kneaded ? "kneaded_leather" : "scraped_hide");
        } else {
            frame.set(frame.held(), 0);
        }
        return !hide.careful() || level.getRandom().nextInt(CAREFUL_WEAR) == 0;
    }

    private static int looked(HidePatches hide, BlockState state, BlockPos pos, Player player) {
        boolean alongX = state.getValue(FACING).getAxis() == Direction.Axis.Z;
        Vec3 eye = player.getEyePosition().subtract(pos.getX(), pos.getY(), pos.getZ());
        Vec3 look = player.getViewVector(1);
        double off = (alongX ? eye.z : eye.x) - 0.5;
        double toward = alongX ? look.z : look.x;
        double far = Math.abs(toward) < 1.0E-4 ? 0 : Math.max(0, -off / toward);
        Vec3 at = eye.add(look.scale(far));
        return hide.at(alongX ? at.x : at.z, at.y, off < 0);
    }

    private void stroke(Level level, BlockPos pos, WorkFrameBlockEntity frame, Player player) {
        if (level.isClientSide()) {
            return;
        }
        FrameWork.Work work = frame.work();
        level.playSound(null, pos, SoundEvents.UI_LOOM_SELECT_PATTERN, SoundSource.BLOCKS, 0.8F, 0.9F + 0.2F * level.getRandom().nextFloat());
        Skills.gain(player, Skill.CRAFTSMANSHIP, 1.5);
        if (frame.done() + 1 < work.strokes()) {
            frame.set(frame.held(), frame.done() + 1);
            return;
        }
        frame.set(ItemStack.EMPTY, 0);
        Block.popResource(level, pos, new ItemStack(work.result(), work.count()));
        Guide.did(player, "wove");
    }
}
