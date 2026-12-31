package net.picklejar.ignemadferrum.fire;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

public final class Tumble {
    private static final int OPEN_SIDES = 2;
    private static final double WIDE = 0.9;
    private static final double SUNK = 0.25;
    private static final double NEARLY_FULL = 0.8;

    private Tumble() {
    }

    static FallingBlockEntity start(ServerLevel level, BlockPos pos, BlockState state) {
        FallingBlockEntity falling = FallingBlockEntity.fall(level, pos, lowered(state));
        falling.setHurtsEntities(EmberBlockEntity.FALL_HURTS, EmberBlockEntity.FALL_HURTS_MOST);
        return falling;
    }

    static BlockState lowered(BlockState state) {
        return state.getBlock() instanceof SlabBlock && state.getValue(SlabBlock.TYPE) == SlabType.TOP ? state.setValue(SlabBlock.TYPE, SlabType.BOTTOM) : state;
    }

    private static boolean joinsSlab(ServerLevel level, BlockPos pos, BlockState there, FallingBlockEntity falling, boolean ember) {
        BlockState upper = ember ? falling.getData(Hearths.FALLING_WOOD.get()) : falling.getBlockState();
        EmberBlockEntity burning = level.getBlockEntity(pos) instanceof EmberBlockEntity found ? found : null;
        BlockState lower = burning == null ? there : burning.wood();
        if (!(upper.getBlock() instanceof SlabBlock) || !lower.is(upper.getBlock()) || upper.getValue(SlabBlock.TYPE) != SlabType.BOTTOM
                || lower.getValue(SlabBlock.TYPE) != SlabType.BOTTOM) {
            return false;
        }
        BlockState whole = lower.setValue(SlabBlock.TYPE, SlabType.DOUBLE).setValue(SlabBlock.WATERLOGGED, false);
        if (burning != null) {
            burning.become(level, whole);
        } else if (!ember) {
            level.setBlock(pos, whole, Block.UPDATE_ALL);
        } else if (level.setBlock(pos, falling.getBlockState(), Block.UPDATE_ALL)) {
            EmberBlockEntity.unpack(level, pos, falling.blockData);
            if (level.getBlockEntity(pos) instanceof EmberBlockEntity landed) {
                landed.become(level, whole);
            }
        }
        falling.dropItem = false;
        return true;
    }

    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof FallingBlockEntity falling)
                || falling.getRemovalReason() != Entity.RemovalReason.DISCARDED) {
            return;
        }
        BlockState state = falling.getBlockState();
        boolean ember = state.getBlock() instanceof EmberBlock && falling.blockData != null;
        BlockPos pos = falling.blockPosition();
        BlockState there = level.getBlockState(pos);
        boolean sunk = falling.onGround() && falling.getY() - pos.getY() > SUNK;
        if (sunk && joinsSlab(level, pos, there, falling, ember)) {
            return;
        }
        boolean landed = !sunk && (ember ? EmberBlockEntity.landed(level, pos) : there.is(state.getBlock()));
        if (sunk && (ember || !state.hasBlockEntity()) && carries(level, pos, there) && FallingBlock.isFree(level.getBlockState(pos.above()))
                && level.setBlock(pos.above(), state, Block.UPDATE_ALL)) {
            pos = pos.above();
            falling.dropItem = false;
            landed = true;
            if (ember) {
                EmberBlockEntity.unpack(level, pos, falling.blockData);
            }
        }
        if (landed) {
            BlockPos top = pos;
            level.getServer().schedule(new TickTask(level.getServer().getTickCount(), () -> roll(level, top, state)));
        } else if (ember) {
            EmberBlockEntity.scatter(level, pos, falling);
        }
    }

    private static boolean carries(ServerLevel level, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= NEARLY_FULL && shape.max(Direction.Axis.X) - shape.min(Direction.Axis.X) >= WIDE
                && shape.max(Direction.Axis.Z) - shape.min(Direction.Axis.Z) >= WIDE;
    }

    private static void roll(ServerLevel level, BlockPos pos, BlockState fallen) {
        BlockState state = level.getBlockState(pos);
        BlockPos below = pos.below();
        if (!state.is(fallen.getBlock())) {
            return;
        }
        if (FallingBlock.isFree(level.getBlockState(below))) {
            fall(level, pos, pos, state);
            return;
        }
        List<Direction> open = Direction.Plane.HORIZONTAL.shuffledCopy(level.getRandom()).stream()
                .filter(side -> level.isLoaded(below.relative(side)) && FallingBlock.isFree(level.getBlockState(below.relative(side)))).toList();
        if (open.size() < OPEN_SIDES) {
            return;
        }
        for (Direction side : open) {
            BlockPos next = pos.relative(side);
            if (!FallingBlock.isFree(level.getBlockState(next)) || level.getBlockState(next).liquid()) {
                continue;
            }
            fall(level, pos, next, state);
            return;
        }
    }

    private static void fall(ServerLevel level, BlockPos pos, BlockPos into, BlockState state) {
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            ember.plunge(level, pos, into, state);
        } else if (!state.hasBlockEntity()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            start(level, into, state);
        }
    }
}
