package net.picklejar.ignemadferrum.fire;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class HeapBlock extends SnowLayerBlock {
    public static final MapCodec<HeapBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("loose").forGetter(block -> block.loose.get()), propertiesCodec()
    ).apply(instance, (loose, properties) -> new HeapBlock(() -> loose, properties)));
    private static final int POUR_TICKS = 2;
    private final Supplier<Item> loose;

    public HeapBlock(Supplier<Item> loose, Properties properties) {
        super(properties);
        this.loose = loose;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public MapCodec<SnowLayerBlock> codec() {
        return (MapCodec) CODEC;
    }

    public BlockState heaped(int layers) {
        return defaultBlockState().setValue(LAYERS, Math.clamp(layers, 1, MAX_HEIGHT));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        level.scheduleTick(pos, this, POUR_TICKS);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        ticks.scheduleTick(pos, this, POUR_TICKS);
        return state;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return state.canBeReplaced() && context.getItemInHand().isEmpty() || super.canBeReplaced(state, context);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean crushed = state.canBeReplaced() && context instanceof EntityCollisionContext falling && falling.getEntity() instanceof FallingBlockEntity;
        return crushed ? Shapes.empty() : super.getCollisionShape(state, level, pos, context);
    }

    protected boolean held(ServerLevel level, BlockPos pos) {
        return false;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos below = pos.below();
        if (level.isOutsideBuildHeight(below) || held(level, pos)) {
            return;
        }
        BlockState under = level.getBlockState(below);
        int layers = state.getValue(LAYERS);
        if (under.is(this)) {
            int moved = Math.min(MAX_HEIGHT - under.getValue(LAYERS), layers);
            if (moved == 0) {
                return;
            }
            level.setBlockAndUpdate(below, under.setValue(LAYERS, under.getValue(LAYERS) + moved));
            level.setBlockAndUpdate(pos, moved == layers ? Blocks.AIR.defaultBlockState() : state.setValue(LAYERS, layers - moved));
        } else if (under.canBeReplaced() && under.getFluidState().isEmpty()) {
            level.setBlockAndUpdate(below, state);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        } else if (under.is(net.picklejar.ignemadferrum.vat.Dripping.CATCHES) || under.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER) || Block.isFaceFull(under.getCollisionShape(level, below), Direction.UP)) {
            return;
        } else {
            slide(state, level, pos, random);
        }
        level.playSound(null, below, getSoundType(state, level, below, null).getFallSound(), SoundSource.BLOCKS, 0.3F, 1.0F);
    }

    private void slide(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(random)) {
            BlockPos next = pos.relative(side);
            BlockState there = level.getBlockState(next);
            BlockState ground = level.getBlockState(next.below());
            boolean settles = ground.canBeReplaced() || Block.isFaceFull(ground.getCollisionShape(level, next.below()), Direction.UP);
            if (settles && there.canBeReplaced() && !there.is(this) && there.getFluidState().isEmpty()) {
                level.setBlockAndUpdate(next, state);
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                return;
            }
            if (there.is(this) && there.getValue(LAYERS) + state.getValue(LAYERS) <= MAX_HEIGHT) {
                level.setBlockAndUpdate(next, there.setValue(LAYERS, there.getValue(LAYERS) + state.getValue(LAYERS)));
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                return;
            }
        }
        if (state.canBeReplaced()) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(new ItemStack(loose.get(), state.getValue(LAYERS)));
    }
}
