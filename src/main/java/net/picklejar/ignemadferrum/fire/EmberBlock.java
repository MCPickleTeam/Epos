package net.picklejar.ignemadferrum.fire;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.IntSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.InsideBlockEffectType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.picklejar.ignemadferrum.wood.FirewoodBlock;
import org.jspecify.annotations.Nullable;

public class EmberBlock extends BaseEntityBlock {
    public static final MapCodec<EmberBlock> CODEC = simpleCodec(EmberBlock::new);
    public static final IntegerProperty COUNT = FirewoodBlock.COUNT;
    public static final Map<Direction, BooleanProperty> FLAMES = new EnumMap<>(Map.of(
            Direction.UP, BlockStateProperties.UP, Direction.NORTH, BlockStateProperties.NORTH, Direction.EAST, BlockStateProperties.EAST,
            Direction.SOUTH, BlockStateProperties.SOUTH, Direction.WEST, BlockStateProperties.WEST));
    private static final double WIND = 0.006;
    private static final double WIND_TURNS = 0.0015;
    private static final double SMOKE_SPREADS = 0.006;
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    private static final int REACT_TICKS = 2;
    private static final int PUFF_TICKS = 7;
    private static final int COOLER = 4;
    private static final int SPARK_ONE_IN = 24;
    private static final int FULL_SPARKS = 40;
    private static final int WISP_ONE_IN = 24;
    private static final int CINDER_ONE_IN = 40;
    private static final int CINDERS_AROUND = 5;
    private static final int CINDERS_ABOVE = 4;
    private static final int FULL_SMOKE = 40;
    private static IntSupplier smokeOneIn = () -> 1;
    private static long smokingAt;
    private static int smoking;
    private static int smokedBefore;
    private static final int SMOKE_THROUGH = 8;

    public enum Stage implements StringRepresentable {
        SMOKE, SMOULDER, HOT, COOLING, CHARRED;

        boolean whole() {
            return this == SMOKE || this == SMOULDER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public EmberBlock(Properties properties) {
        super(properties.dynamicShape());
        registerDefaultState(burning(stateDefinition.any().setValue(COUNT, FirewoodBlock.MOST).setValue(STAGE, Stage.HOT), Set.of()));
    }

    public static BlockState burning(BlockState state, Set<Direction> sides) {
        for (Map.Entry<Direction, BooleanProperty> flame : FLAMES.entrySet()) {
            state = state.setValue(flame.getValue(), sides.contains(flame.getKey()));
        }
        return state;
    }

    public static boolean flaming(BlockState state) {
        return FLAMES.values().stream().anyMatch(state::getValue);
    }

    public static Set<Direction> open(Level level, BlockPos pos) {
        Set<Direction> open = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next) && !seals(level.getBlockState(next), level, next, side.getOpposite())) {
                open.add(side);
            }
        }
        return open;
    }

    private static boolean seals(BlockState state, BlockGetter level, BlockPos pos, Direction face) {
        return state.getBlock() instanceof EmberBlock && level.getBlockEntity(pos) instanceof EmberBlockEntity ember && ember.firewood()
                || state.isFaceSturdy(level, pos, face) && state.getBlock() instanceof EmberBlock || state.getBlock() instanceof FirewoodBlock || state.getBlock() instanceof CharcoalPileBlock
                || face == Direction.UP && state.is(net.picklejar.ignemadferrum.vat.Dripping.CATCHES)
                || state.isFaceSturdy(level, pos, face) && !state.isFlammable(level, pos, face) && !state.ignitedByLava();
    }

    public static boolean wet(Level level, BlockPos pos, Set<Direction> open) {
        return open.contains(Direction.UP) && level.isRainingAt(pos.above()) || soaked(level, pos, open);
    }

    static boolean soaked(Level level, BlockPos pos, Set<Direction> open) {
        return open.stream().anyMatch(side -> level.getFluidState(pos.relative(side)).is(FluidTags.WATER));
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        if (ability != ItemAbilities.FIRESTARTER_LIGHT) {
            return super.getToolModifiedState(state, context, ability, simulate);
        }
        if (!simulate && state.getValue(STAGE) == Stage.CHARRED && context.getLevel() instanceof ServerLevel level
                && level.getBlockEntity(context.getClickedPos()) instanceof EmberBlockEntity ember) {
            EmberBlockEntity.spark(level, context.getClickedPos());
            ember.relight(level, level.getRandom());
            return level.getBlockState(context.getClickedPos());
        }
        return simulate && state.getValue(STAGE) == Stage.CHARRED ? state.setValue(STAGE, Stage.HOT) : state;
    }

    @Override
    protected MapCodec<EmberBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(COUNT, STAGE).add(FLAMES.values().toArray(BooleanProperty[]::new));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof EmberBlockEntity ember && !ember.firewood() ? ember.wood().getShape(level, pos, context)
                : Block.column(16.0, 0.0, FirewoodBlock.height(state.getValue(COUNT)));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof EmberBlockEntity ember && !ember.firewood() ? ember.wood().getCollisionShape(level, pos, context)
                : getShape(state, level, pos, context);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!smothered(level, pos, stack) || !(level.getBlockEntity(pos) instanceof EmberBlockEntity ember)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (level instanceof ServerLevel server) {
            BlockState thrown = stack.getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState() : Blocks.DIRT.defaultBlockState();
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, thrown), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 40, 0.4, 0.3, 0.4, 0.05);
            server.playSound(null, pos, thrown.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
            stack.consume(1, player);
            ember.douse(server, pos, state);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof EmberBlockEntity ember)) {
            return InteractionResult.PASS;
        }
        if (beaten(level, pos, player, player.getMainHandItem())) {
            if (level instanceof ServerLevel server) {
                ember.douse(server, pos, state);
                Scorch.beat(server, player);
            }
            return InteractionResult.SUCCESS;
        }
        return ember.swing(level, player) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    public static BlockState beneath(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getBlock() instanceof EmberBlock && level.getBlockEntity(pos) instanceof EmberBlockEntity ember && ember.glows() ? ember.wood() : state;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockState beneath = beneath(level, pos, state);
        return beneath == state ? super.getDestroyProgress(state, player, level, pos) : beneath.getDestroyProgress(player, level, pos);
    }

    public static boolean smothered(Level level, BlockPos pos, ItemStack held) {
        BlockState state = level.getBlockState(pos);
        return held.is(Burning.SMOTHERS_FIRE) && state.getBlock() instanceof EmberBlock && state.getValue(STAGE) != Stage.CHARRED
                && level.getBlockEntity(pos) instanceof EmberBlockEntity ember && !ember.firewood();
    }

    public static boolean beaten(Level level, BlockPos pos, Player player, ItemStack held) {
        BlockState state = level.getBlockState(pos);
        return held.isEmpty() && state.getBlock() instanceof EmberBlock && (state.getValue(STAGE).whole() || state.getValue(STAGE) == Stage.COOLING) && !open(level, pos).isEmpty()
                && level.getBlockEntity(pos) instanceof EmberBlockEntity ember && (player.isSecondaryUseActive() || !ember.swings());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EmberBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!old.is(this)) {
            level.scheduleTick(pos, this, REACT_TICKS);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
            BlockPos neighbourPos, BlockState neighbour, RandomSource random) {
        ticks.scheduleTick(pos, this, REACT_TICKS);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            ember.smoulder(level, pos, state, random);
        }
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean precise) {
        if (state.getValue(STAGE) == Stage.HOT && level.getBlockEntity(pos) instanceof EmberBlockEntity ember && Burning.flimsy(level, pos, ember.wood())) {
            effects.apply(InsideBlockEffectType.FIRE_IGNITE);
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof EmberBlockEntity glowing && glowing.glows()) {
            return glowing.wood().getDrops(params);
        }
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof EmberBlockEntity ember
                ? ember.remains(params.getLevel(), state, params.getLevel().getRandom()) : List.of(new ItemStack(Hearths.item("ash")));
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() && state.getValue(STAGE) != Stage.CHARRED ? createTickerHelper(type, Hearths.EMBER_ENTITY.get(), EmberBlock::fume) : null;
    }

    public static void thinSmoke(IntSupplier oneIn) {
        smokeOneIn = oneIn;
    }

    private static boolean crowded(RandomSource random, int full) {
        return random.nextInt(Math.max(1, Math.ceilDiv(smokedBefore, full))) != 0;
    }

    private static void fume(Level level, BlockPos pos, BlockState state, EmberBlockEntity ember) {
        RandomSource random = level.getRandom();
        if (level.getGameTime() != smokingAt) {
            smokingAt = level.getGameTime();
            smokedBefore = smoking;
            smoking = 0;
        }
        smoking++;
        Stage stage = state.getValue(STAGE);
        boolean burns = stage == Stage.HOT;
        int every = burns ? PUFF_TICKS / 2 : stage == Stage.COOLING ? PUFF_TICKS * COOLER : PUFF_TICKS;
        boolean puffs = !ember.glows() && !crowded(random, FULL_SMOKE) && Math.floorMod(level.getGameTime() + pos.hashCode(), every) == 0 && random.nextInt(smokeOneIn.getAsInt()) == 0;
        int sparksOneIn = burns ? SPARK_ONE_IN / 4 : stage == Stage.SMOULDER ? SPARK_ONE_IN / 2 : SPARK_ONE_IN;
        boolean sparks = random.nextInt(sparksOneIn) == 0 && !crowded(random, FULL_SPARKS);
        if (stage != Stage.SMOKE && random.nextInt(burns ? CINDER_ONE_IN : CINDER_ONE_IN * 2) == 0 && !crowded(random, FULL_SPARKS)) {
            cinder(level, pos, random);
        }
        boolean wisps = (ember.glows() || stage == Stage.COOLING) && random.nextInt(WISP_ONE_IN * smokeOneIn.getAsInt()) == 0 && !crowded(random, FULL_SMOKE);
        if (!puffs && !sparks && !wisps) {
            return;
        }
        List<Direction> open = List.copyOf(open(level, pos));
        double top = FirewoodBlock.height(state.getValue(COUNT)) / 16.0;
        if (puffs) {
            (smokedBefore > FULL_SMOKE && !open.isEmpty() ? List.of(Util.getRandom(open, random)) : open).forEach(side -> smoke(level, burns ? Hearths.SOOT.get() : ParticleTypes.CAMPFIRE_COSY_SMOKE, pos, side, top, random));
        }
        if (wisps && !open.isEmpty()) {
            if (random.nextInt(3) == 0) {
                smoke(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, pos, Util.getRandom(open, random), top, random);
            } else {
                emit(level, ParticleTypes.SMOKE, pos, Util.getRandom(open, random), top, random, 0.02);
            }
        }
        if (sparks && !open.isEmpty()) {
            emit(level, Hearths.SPARK.get(), pos, Util.getRandom(open, random), top, random, 0.03 + random.nextDouble() * 0.05);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.CHARRED || crowded(random, FULL_SMOKE)) {
            return;
        }
        List<Direction> open = List.copyOf(open(level, pos));
        if (open.isEmpty()) {
            seep(level, pos, random);
            return;
        }
        Direction side = Util.getRandom(open, random);
        double top = FirewoodBlock.height(state.getValue(COUNT)) / 16.0;
        if (stage == Stage.HOT) {
            emit(level, ParticleTypes.LARGE_SMOKE, pos, side, top, random, 0.02);
            emit(level, Hearths.SPARK.get(), pos, side, top, random, 0.03 + random.nextDouble() * 0.05);
            if (random.nextInt(24) == 0) {
                level.playLocalSound(pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0F + random.nextFloat(), 0.3F + random.nextFloat() * 0.7F, false);
            }
        }
        if (random.nextInt(6) == 0) {
            level.playLocalSound(pos, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.5F + random.nextFloat() * 0.5F, 0.6F + random.nextFloat() * 0.7F, false);
        }
    }

    private static void smoke(Level level, ParticleOptions what, BlockPos pos, Direction side, double top, RandomSource random) {
        double lean = level.getGameTime() * WIND_TURNS;
        level.addAlwaysVisibleParticle(what, true, along(pos.getX(), side.getStepX(), 1.0, random),
                along(pos.getY(), side.getStepY(), top, random), along(pos.getZ(), side.getStepZ(), 1.0, random),
                Math.cos(lean) * WIND + random.nextGaussian() * SMOKE_SPREADS, 0.045 + random.nextDouble() * 0.02,
                Math.sin(lean * 0.7) * WIND + random.nextGaussian() * SMOKE_SPREADS);
    }

    private static void cinder(Level level, BlockPos pos, RandomSource random) {
        BlockPos near = pos.offset(random.nextInt(CINDERS_AROUND * 2 + 1) - CINDERS_AROUND, random.nextInt(CINDERS_ABOVE + 1), random.nextInt(CINDERS_AROUND * 2 + 1) - CINDERS_AROUND);
        if (level.getBlockState(near).isAir()) {
            level.addParticle(Hearths.CINDER.get(), near.getX() + random.nextDouble(), near.getY() + random.nextDouble(), near.getZ() + random.nextDouble(), 0.0, 0.0, 0.0);
        }
    }

    private static void emit(Level level, ParticleOptions what, BlockPos pos, Direction side, double top, RandomSource random, double rise) {
        level.addParticle(what, along(pos.getX(), side.getStepX(), 1.0, random), along(pos.getY(), side.getStepY(), top, random),
                along(pos.getZ(), side.getStepZ(), 1.0, random), side.getStepX() * 0.02, rise, side.getStepZ() * 0.02);
    }

    private static double along(int from, int step, double size, RandomSource random) {
        return from + (step == 0 ? random.nextDouble() * size : step > 0 ? size + 0.06 : -0.06);
    }

    private static void seep(Level level, BlockPos pos, RandomSource random) {
        BlockPos air = pos.above();
        for (int up = 1; up < SMOKE_THROUGH && level.getBlockState(air).isCollisionShapeFullBlock(level, air); up++) {
            air = air.above();
        }
        if (random.nextInt(6 * smokeOneIn.getAsInt()) == 0 && !level.getBlockState(air).isCollisionShapeFullBlock(level, air)) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, pos.getX() + random.nextDouble(), air.getY() + 0.1,
                    pos.getZ() + random.nextDouble(), 0.0, 0.05, 0.0);
        }
    }
}
