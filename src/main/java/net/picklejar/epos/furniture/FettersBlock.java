package net.picklejar.epos.furniture;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.picklejar.epos.entity.Captivity;

public class FettersBlock extends Block {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public enum Kind {
        PILLORY(0.45, 0), SHACKLES(0.1, -1), HEADSMAN_BLOCK(0.95, 0);

        private final double behind;
        private final int down;

        Kind(double behind, int down) {
            this.behind = behind;
            this.down = down;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private final Kind kind;

    public FettersBlock(Kind kind, Properties properties) {
        super(properties.noOcclusion());
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public Kind kind() {
        return kind;
    }

    public Vec3 spot(BlockState state, BlockPos pos) {
        Direction front = state.getValue(FACING);
        return new Vec3(pos.getX() + 0.5 - front.getStepX() * kind.behind, pos.getY() + kind.down, pos.getZ() + 0.5 - front.getStepZ() * kind.behind);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction front = kind != Kind.SHACKLES ? context.getHorizontalDirection().getOpposite()
                : context.getClickedFace().getAxis().isVertical() ? null : context.getClickedFace();
        if (front == null) {
            return null;
        }
        BlockState state = defaultBlockState().setValue(FACING, front);
        return canSurvive(state, context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (kind != Kind.SHACKLES) {
            return true;
        }
        Direction front = state.getValue(FACING);
        BlockPos wall = pos.relative(front.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, front);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        return direction == state.getValue(FACING).getOpposite() && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : state;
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
        return switch (kind) {
            case PILLORY -> state.getValue(FACING).getAxis() == Direction.Axis.Z ? Block.box(0, 0, 7, 16, 25, 9) : Block.box(7, 0, 0, 9, 25, 16);
            case HEADSMAN_BLOCK -> Block.box(3, 0, 3, 13, 8, 13);
            case SHACKLES -> switch (state.getValue(FACING)) {
                case SOUTH -> Block.box(2, 4, 0, 14, 15, 3);
                case WEST -> Block.box(13, 4, 2, 16, 15, 14);
                case EAST -> Block.box(0, 4, 2, 3, 15, 14);
                default -> Block.box(2, 4, 13, 14, 15, 16);
            };
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind == Kind.SHACKLES ? net.minecraft.world.phys.shapes.Shapes.empty() : getShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer keeper) {
            Captivity.use(keeper, pos, state);
        }
        return InteractionResult.SUCCESS;
    }
}
