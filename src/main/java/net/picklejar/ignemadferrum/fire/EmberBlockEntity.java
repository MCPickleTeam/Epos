package net.picklejar.ignemadferrum.fire;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.model.data.ModelData;
import net.neoforged.neoforge.model.data.ModelProperty;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.vat.Dripping;
import net.picklejar.ignemadferrum.wood.FirewoodBlock;
import org.jspecify.annotations.Nullable;

public class EmberBlockEntity extends BlockEntity {
    private static final int OPEN_TICKS = 20;
    private static final int RAIN_DOUSES_ONE_IN = 15;
    private static final int STORM_DOUSES_ONE_IN = 4;
    private static final int SEALED_TICKS = 40;
    private static final int FIREWOOD_ONE_IN = 3;
    private static final int UP_ONE_IN = 10;
    private static final int ASIDE_ONE_IN = 20;
    private static final int DOWN_ONE_IN = 40;
    private static final int CORNER_SLOWER = 2;
    private static final int FLARES_FASTER = 3;
    private static final int SMOULDER_SLOWER = 3;
    private static final int PLANT_ONE_IN = 34;
    private static final int DROPS_FROM = 4;
    private static final int DROPS_SPREAD = 5;
    private static final int DROPS_OF = 32;
    private static final int LICK_ONE_IN = 4;
    private static final long LICK_MIX = 31;
    private static final int LIGHT_ASH_ONE_IN = 4;
    private static final int FIREWOOD_IN_LOG = 4;
    static final float FALL_HURTS = 1.0F;
    static final int FALL_HURTS_MOST = 6;
    private static final double CORE = 0.25;
    private static final int WATCHES = 3;
    private static final int SMOULDERS_LONGER = 4;
    private static final int FLAMES_REACH = 3;
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    private static final int KEEPING = Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS;
    public static final ModelProperty<BlockState> BURNING = new ModelProperty<>();
    private BlockState wood;
    private @Nullable CompoundTag kept;
    private @Nullable BlockEntity housed;
    private @Nullable Direction twin;
    private BlockPos origin;
    private long last = -1;
    private int age;
    private int charred;
    private int burnt;
    private boolean spent;

    public EmberBlockEntity(BlockPos pos, BlockState state) {
        super(Hearths.EMBER_ENTITY.get(), pos, state);
        wood = usual(state.getValue(EmberBlock.COUNT));
        origin = pos;
    }

    public static BlockState usual(int count) {
        return Hearths.block("oak_firewood").defaultBlockState().setValue(FirewoodBlock.COUNT, count);
    }

    public static BlockState kindle(Level level, BlockPos pos, BlockState state, BlockPos origin) {
        Direction twin = Burning.twin(state);
        if (twin != null && !level.getBlockState(pos.relative(twin)).is(state.getBlock())) {
            twin = null;
        }
        if (twin != null) {
            BlockPos other = pos.relative(twin);
            lay(level, other, level.getBlockState(other), origin, twin.getOpposite());
        }
        lay(level, pos, state, origin, twin);
        if (level instanceof ServerLevel server) {
            spark(server, pos);
        }
        return level.getBlockState(pos);
    }

    static void glow(ServerLevel level, BlockPos pos, BlockState state, BlockPos origin) {
        lay(level, pos, state, origin, null);
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            ember.stage(level, EmberBlock.Stage.SMOULDER);
        }
    }

    public boolean glows() {
        return level != null && getBlockState().getValueOrElse(EmberBlock.STAGE, EmberBlock.Stage.SMOKE) == EmberBlock.Stage.SMOULDER
                && !firewood() && !wood.is(Burning.ONLY_SMOULDERS) && !Burning.burns(level, worldPosition, wood);
    }

    private static void lay(Level level, BlockPos pos, BlockState state, BlockPos origin, @Nullable Direction twin) {
        BlockEntity before = level.isClientSide() ? null : level.getBlockEntity(pos);
        CompoundTag kept = before == null ? null : before.saveWithFullMetadata(level.registryAccess());
        BlockState ember = Hearths.block("ember").defaultBlockState()
                .setValue(EmberBlock.COUNT, state.getBlock() instanceof FirewoodBlock ? state.getValue(FirewoodBlock.COUNT) : FirewoodBlock.MOST)
                .setValue(EmberBlock.STAGE, Burning.flares(level, pos, state) ? EmberBlock.Stage.HOT : EmberBlock.Stage.SMOKE);
        level.setBlock(pos, ember, twin == null ? KEEPING : QUIET);
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity entity) {
            entity.wood = state;
            entity.kept = kept;
            entity.origin = origin.immutable();
            entity.twin = twin;
            entity.setChanged();
            level.sendBlockUpdated(pos, ember, ember, Block.UPDATE_ALL);
        }
    }

    static void spark(ServerLevel level, BlockPos pos) {
        level.sendParticles(Hearths.SPARK.get(), pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 14, 0.35, 0.25, 0.35, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
    }

    public BlockState wood() {
        return wood;
    }

    public boolean firewood() {
        return wood.getBlock() instanceof FirewoodBlock;
    }

    public boolean houses() {
        return kept != null;
    }

    public @Nullable BlockEntity housed() {
        if (housed == null && kept != null && level != null) {
            housed = BlockEntity.loadStatic(worldPosition, wood, kept, level.registryAccess());
            if (housed != null) {
                housed.setLevel(level);
            }
        }
        return housed;
    }

    private static int ticks(int seconds) {
        return Math.max(1, seconds * 20);
    }

    private boolean flares() {
        return level != null && Burning.flares(level, worldPosition, wood);
    }

    private boolean flimsy() {
        return level != null && Burning.flimsy(level, worldPosition, wood);
    }

    private int kindleTicks() {
        return ticks(firewood() ? ModConfigs.getGameplay().getFirewoodKindleSeconds() : ModConfigs.getGameplay().getWoodKindleSeconds());
    }

    private int burnTicks() {
        Charring charring = firewood() ? null : Charring.of(wood);
        if (charring != null && charring.seconds().isPresent()) {
            return ticks(charring.seconds().get());
        }
        return ticks(firewood() ? ModConfigs.getGameplay().getFirewoodBurnSeconds()
                : flares() ? ModConfigs.getGameplay().getFlareBurnSeconds() : ModConfigs.getGameplay().getWoodBurnSeconds());
    }

    private boolean dies(ServerLevel level, EmberBlock.Stage stage, RandomSource random) {
        var config = ModConfigs.getGameplay();
        if (stage == EmberBlock.Stage.SMOULDER) {
            return random.nextDouble() < config.getSmoulderDieChance();
        }
        if (firewood() || heated(level)) {
            return random.nextDouble() < config.getFirewoodDieChance();
        }
        return random.nextDouble() >= (Burning.stubborn(level, worldPosition, wood) ? config.getLogCatchChance() : config.getWoodCatchChance());
    }

    private boolean heated(ServerLevel level) {
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (level.isLoaded(next) && level.getBlockState(next).getBlock() instanceof EmberBlock
                    && level.getBlockState(next).getValue(EmberBlock.STAGE) == EmberBlock.Stage.HOT) {
                return true;
            }
        }
        return false;
    }

    private @Nullable EmberBlockEntity other() {
        return twin != null && level != null && level.getBlockEntity(worldPosition.relative(twin)) instanceof EmberBlockEntity ember
                && ember.twin == twin.getOpposite() ? ember : null;
    }

    public void smoulder(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (falls(level, pos, state, random)) {
            return;
        }
        if (flimsy() && twin != Direction.DOWN && FallingBlock.isFree(level.getBlockState(pos.below())) && !wood.canSurvive(level, pos)) {
            level.removeBlock(pos, false);
            return;
        }
        if (state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.CHARRED) {
            last = -1;
            return;
        }
        if (hangs(level, pos) && loosens(state)) {
            breakUp(level, pos, state);
            return;
        }
        if (state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.COOLING && EmberBlock.wet(level, pos, EmberBlock.open(level, pos))) {
            douse(level, pos, state);
            return;
        }
        long now = level.getGameTime();
        int passed = last < 0 ? 0 : (int) Math.clamp(now - last, 0, SEALED_TICKS);
        last = now;
        age += passed;
        if (state.getValue(EmberBlock.STAGE) != EmberBlock.Stage.SMOKE && !firewood() && !glows()) {
            FireWeather.burns(level, pos);
        }
        EmberBlockEntity other = other();
        boolean led = other != null && twin.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        if (state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.COOLING) {
            if (!led && age >= ticks(ModConfigs.getGameplay().getCoolingSeconds()) && !rests(level, pos)
                    && (other == null || twin == Direction.UP || !rests(level, other.worldPosition)) && !burnsAround(level, pos)) {
                settle(level);
                return;
            }
            setChanged();
            level.scheduleTick(pos, state.getBlock(), SEALED_TICKS);
            return;
        }
        Set<Direction> open = EmberBlock.open(level, pos);
        if (EmberBlock.wet(level, pos, open) && !withstands(level, pos, state, open, random)) {
            douse(level, pos, state);
            return;
        }
        EmberBlock.Stage stage = state.getValue(EmberBlock.STAGE);
        if (!led && stage.whole() && age >= (stage == EmberBlock.Stage.SMOKE ? kindleTicks()
                : ticks(ModConfigs.getGameplay().getSmoulderSeconds()) * (wood.is(Burning.ONLY_SMOULDERS) || glows() ? SMOULDERS_LONGER : 1))) {
            if (glows()) {
                settle(level);
                return;
            }
            if (!open.isEmpty() && dies(level, stage, random)) {
                douse(level, pos, state);
                return;
            }
            if (stage == EmberBlock.Stage.SMOULDER && wood.is(Burning.ONLY_SMOULDERS)) {
                settle(level);
                return;
            }
            age = 0;
            stage = stage == EmberBlock.Stage.SMOKE ? EmberBlock.Stage.SMOULDER : EmberBlock.Stage.HOT;
        }
        boolean hot = stage == EmberBlock.Stage.HOT;
        if (stage != EmberBlock.Stage.SMOKE && !glows()) {
            spread(level, pos, random, hot);
        }
        if (open.isEmpty() && !glows()) {
            charred += passed;
        } else if (hot) {
            burnt += passed;
        }
        if (!led && burnt >= burnTicks()) {
            if (!falls(level, pos, state, random)) {
                burnOut(level, pos, state, random);
            }
            return;
        }
        if (!led && charred >= (firewood() ? ticks(ModConfigs.getGameplay().getCharcoalSeconds()) : burnTicks())) {
            Dripping.from(level, pos, wood, firewood() ? state.getValue(EmberBlock.COUNT) * left() : left());
            if (firewood()) {
                turnToCharcoal(level, pos, state, random);
            } else if (chars()) {
                settle(level);
            } else {
                goOut(level);
            }
            return;
        }
        BlockState burning = EmberBlock.burning(state.setValue(EmberBlock.STAGE, stage), hot ? licked(pos, open) : Set.of());
        if (burning != state) {
            level.setBlockAndUpdate(pos, burning);
            if (other != null && !led) {
                level.setBlockAndUpdate(other.worldPosition, other.getBlockState().setValue(EmberBlock.STAGE, burning.getValue(EmberBlock.STAGE)));
            }
        }
        setChanged();
        level.scheduleTick(pos, state.getBlock(), (open.isEmpty() ? SEALED_TICKS : OPEN_TICKS) - random.nextInt(5));
    }

    private boolean withstands(ServerLevel level, BlockPos pos, BlockState state, Set<Direction> open, RandomSource random) {
        return state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.HOT && !firewood() && !EmberBlock.soaked(level, pos, open)
                && random.nextInt(level.isThundering() ? STORM_DOUSES_ONE_IN : RAIN_DOUSES_ONE_IN) != 0;
    }

    private Set<Direction> licked(BlockPos pos, Set<Direction> open) {
        if (flimsy()) {
            return Set.of();
        }
        if (firewood() || flares()) {
            return open;
        }
        return open.stream().filter(side -> side == Direction.UP || Math.floorMod(HashCommon.mix(pos.asLong() * LICK_MIX + side.ordinal()), LICK_ONE_IN) == 0).collect(Collectors.toSet());
    }

    private void spread(ServerLevel level, BlockPos pos, RandomSource random, boolean hot) {
        boolean flares = flares();
        boolean flimsy = flimsy();
        boolean warmed = flares || !hot || burnt >= ticks(ModConfigs.getGameplay().getHeatSeconds());
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (!level.isLoaded(next) || side == Direction.DOWN && level.getBlockState(next).is(Dripping.CATCHES) || wood.is(Burning.ONLY_SMOULDERS) && level.getBlockState(next).is(Burning.ONLY_SMOULDERS)) {
                continue;
            }
            if (hot && !firewood()) {
                Burning.glow(level, next, origin);
            }
            boolean stack = firewood() && level.getBlockState(next).getBlock() instanceof FirewoodBlock;
            if (!stack && !warmed) {
                continue;
            }
            if (hot) {
                Burning.scorch(level, next);
            }
            int slow = side == Direction.UP ? UP_ONE_IN : side == Direction.DOWN ? DOWN_ONE_IN : ASIDE_ONE_IN;
            if (random.nextInt((stack ? FIREWOOD_ONE_IN : flimsy ? PLANT_ONE_IN : flares ? slow / FLARES_FASTER : slow) * (hot ? 1 : SMOULDER_SLOWER)) == 0) {
                Burning.heat(level, next, origin);
            }
        }
        if (warmed && !firewood()) {
            int slow = (flimsy ? PLANT_ONE_IN : flares ? ASIDE_ONE_IN / FLARES_FASTER : ASIDE_ONE_IN) * CORNER_SLOWER * (hot ? 1 : SMOULDER_SLOWER);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (random.nextInt(slow) == 0) {
                    corner(level, pos, side);
                }
            }
        }
        if (hot && warmed && !flimsy) {
            rise(level, pos, random, flares ? UP_ONE_IN / FLARES_FASTER : UP_ONE_IN);
        }
    }

    private void corner(ServerLevel level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side).relative(side.getClockWise());
        if (level.isLoaded(next) && !(wood.is(Burning.ONLY_SMOULDERS) && level.getBlockState(next).is(Burning.ONLY_SMOULDERS))
                && (passes(level, pos.relative(side)) || passes(level, pos.relative(side.getClockWise())))) {
            Burning.heat(level, next, origin);
        }
    }

    private static boolean passes(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isCollisionShapeFullBlock(level, pos) || Collapse.joins(level, pos, state);
    }

    private void rise(ServerLevel level, BlockPos pos, RandomSource random, int slow) {
        for (int up = 1; up <= FLAMES_REACH; up++) {
            BlockPos above = pos.above(up);
            if (!level.getBlockState(above).isAir()) {
                if (up > 1 && random.nextInt(slow * up) == 0) {
                    Burning.heat(level, above, origin);
                }
                return;
            }
        }
    }

    void rekindle(ServerLevel level, BlockPos pos, BlockState state) {
        Set<Direction> open = EmberBlock.open(level, pos);
        if (state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.CHARRED && !EmberBlock.wet(level, pos, open)
                && !spent && (firewood() || Burning.ours() && !open.isEmpty())) {
            relight(level, level.getRandom());
        }
    }

    void relight(ServerLevel level, RandomSource random) {
        spent = random.nextDouble() >= left();
        setChanged();
        if (!spent) {
            stage(level, EmberBlock.Stage.HOT);
        }
    }

    void stage(Level level, EmberBlock.Stage stage) {
        EmberBlockEntity other = other();
        for (EmberBlockEntity half : other == null ? List.of(this) : List.of(this, other)) {
            level.setBlockAndUpdate(half.worldPosition, EmberBlock.burning(half.getBlockState().setValue(EmberBlock.STAGE, stage), Set.of()));
            level.scheduleTick(half.worldPosition, half.getBlockState().getBlock(), OPEN_TICKS);
        }
    }

    private boolean chars() {
        if (firewood() || Charring.charred(wood) == null) {
            return false;
        }
        EmberBlockEntity other = other();
        for (EmberBlockEntity half : other == null ? List.of(this) : List.of(this, other)) {
            BlockState charred = Charring.charred(half.wood);
            half.wood = charred == null ? half.wood : charred;
            half.housed = null;
            half.setChanged();
        }
        return true;
    }

    private void burnOut(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        Charring charring = Charring.of(wood);
        if (charring == null || random.nextDouble() >= charring.chance() || !chars()) {
            crumble(level, pos, state, random);
            return;
        }
        EmberBlockEntity other = other();
        for (EmberBlockEntity half : other == null ? List.of(this) : List.of(this, other)) {
            half.age = 0;
        }
        stage(level, EmberBlock.Stage.COOLING);
    }

    private void goOut(ServerLevel level) {
        charred = 0;
        stage(level, EmberBlock.Stage.CHARRED);
    }

    private boolean falls(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (twin != null || pos.getY() <= level.getMinY() || !FallingBlock.isFree(level.getBlockState(pos.below()))) {
            return false;
        }
        if (!loosens(state)) {
            return false;
        }
        plunge(level, pos, pos, state);
        Collapse.around(level, pos);
        return true;
    }

    void comeDown(ServerLevel level, BlockPos pos, BlockState state) {
        if (twin == null) {
            plunge(level, pos, pos, state);
        } else {
            breakUp(level, pos, state);
        }
    }

    private void breakUp(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getValue(EmberBlock.STAGE).whole() || state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.COOLING || chars()) {
            settle(level);
        }
        level.destroyBlock(pos, true);
    }

    void plunge(ServerLevel level, BlockPos pos, BlockPos into, BlockState state) {
        wood = Tumble.lowered(wood);
        CompoundTag own = saveCustomOnly(level.registryAccess());
        kept = null;
        housed = null;
        BlockState burning = wood;
        if (!into.equals(pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        FallingBlockEntity falling = Tumble.start(level, into, EmberBlock.burning(state, Set.of()));
        falling.blockData = own;
        falling.dropItem = false;
        falling.setData(Hearths.FALLING_WOOD.get(), burning);
    }

    private boolean loosens(BlockState state) {
        if (firewood()) {
            return true;
        }
        return switch (state.getValue(EmberBlock.STAGE)) {
            case COOLING, CHARRED -> !flimsy();
            case HOT -> !flimsy() && !wood.is(BlockTags.LEAVES)
                    && burnt >= burnTicks() * (DROPS_FROM + Math.floorMod(HashCommon.mix(worldPosition.asLong()), DROPS_SPREAD)) / DROPS_OF;
            default -> false;
        };
    }

    static boolean landed(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EmberBlockEntity ember && ember.last < 0;
    }

    static void unpack(ServerLevel level, BlockPos pos, CompoundTag data) {
        if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
            ember.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
            ember.become(level, ember.wood);
        }
    }

    void become(ServerLevel level, BlockState look) {
        wood = look;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }

    static void scatter(ServerLevel level, BlockPos pos, FallingBlockEntity falling) {
        EmberBlockEntity lost = new EmberBlockEntity(pos, falling.getBlockState());
        lost.setLevel(level);
        lost.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), falling.blockData));
        lost.remains(level, falling.getBlockState(), level.getRandom()).forEach(stack -> Block.popResource(level, pos, stack));
        BlockEntity inner = lost.housed();
        if (inner != null) {
            inner.preRemoveSideEffects(pos, lost.wood);
        }
    }

    private boolean hangs(ServerLevel level, BlockPos pos) {
        return twin != null && twin != Direction.DOWN && FallingBlock.isFree(level.getBlockState(pos.below()))
                && (twin == Direction.UP || FallingBlock.isFree(level.getBlockState(pos.relative(twin).below())));
    }

    private static boolean rests(ServerLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.getBlock() instanceof EmberBlock && below.getValue(EmberBlock.STAGE) != EmberBlock.Stage.CHARRED;
    }

    private static boolean burnsAround(ServerLevel level, BlockPos pos) {
        for (BlockPos near : BlockPos.betweenClosed(pos.offset(-WATCHES, -WATCHES, -WATCHES), pos.offset(WATCHES, 1, WATCHES))) {
            if (level.isLoaded(near) && level.getBlockState(near).getBlock() instanceof EmberBlock) {
                EmberBlock.Stage stage = level.getBlockState(near).getValue(EmberBlock.STAGE);
                if (stage != EmberBlock.Stage.COOLING && stage != EmberBlock.Stage.CHARRED) {
                    return true;
                }
            }
        }
        return false;
    }

    boolean swings() {
        return wood.getBlock() instanceof DoorBlock || wood.getBlock() instanceof TrapDoorBlock || wood.getBlock() instanceof FenceGateBlock;
    }

    public boolean swing(Level level, Player player) {
        if (!swings()) {
            return false;
        }
        boolean opens = !wood.getValue(BlockStateProperties.OPEN);
        EmberBlockEntity other = other();
        for (EmberBlockEntity half : other == null ? List.of(this) : List.of(this, other)) {
            half.wood = half.wood.setValue(BlockStateProperties.OPEN, opens);
            half.setChanged();
            level.sendBlockUpdated(half.worldPosition, half.getBlockState(), half.getBlockState(), Block.UPDATE_ALL);
        }
        level.playSound(player, worldPosition, opens ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    private double left() {
        return Math.clamp(1.0 - (double) burnt / burnTicks(), 0.0, 1.0);
    }

    private int pieces(BlockState state) {
        return wood.is(Burning.LEAVES_ASH) ? 0 : firewood() ? state.getValue(EmberBlock.COUNT) : wood.is(BlockTags.LOGS_THAT_BURN) ? FIREWOOD_IN_LOG : 0;
    }

    public void douse(ServerLevel level, BlockPos pos, BlockState state) {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
        if (!state.getValue(EmberBlock.STAGE).whole() && state.getValue(EmberBlock.STAGE) != EmberBlock.Stage.COOLING && !chars()) {
            if (flimsy()) {
                level.removeBlock(pos, false);
                return;
            }
            spent = false;
            stage(level, EmberBlock.Stage.CHARRED);
            return;
        }
        settle(level);
    }

    private void settle(ServerLevel level) {
        if (wood.is(Burning.ONLY_SMOULDERS) && getBlockState().getValue(EmberBlock.STAGE) == EmberBlock.Stage.SMOULDER) {
            wood = wood.trySetValue(Burning.SMOULDERED, true);
        }
        EmberBlockEntity other = other();
        if (other != null) {
            other.restore(level, QUIET);
        }
        restore(level, other == null ? KEEPING : QUIET);
        if (wood.is(Burning.CHARRED_WOOD) || wood.is(Burning.ONLY_SMOULDERS)) {
            Collapse.around(level, worldPosition);
        }
    }

    private void restore(ServerLevel level, int flags) {
        BlockState fitting = firewood() || flags == QUIET ? wood : Block.updateFromNeighbourShapes(wood, level, worldPosition);
        boolean loose = fitting.isAir();
        level.setBlock(worldPosition, loose ? wood : fitting, loose ? QUIET : flags);
        BlockEntity back = kept == null ? null : level.getBlockEntity(worldPosition);
        if (back != null) {
            back.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), kept));
            back.setChanged();
        }
        if (loose) {
            level.destroyBlock(worldPosition, true);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        BlockEntity inner = housed();
        if (inner != null) {
            inner.preRemoveSideEffects(pos, wood);
        }
        EmberBlockEntity other = other();
        if (other != null) {
            other.twin = null;
            server.setBlock(other.worldPosition, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    List<ItemStack> remains(ServerLevel level, BlockState state, RandomSource random) {
        if (state.getValue(EmberBlock.STAGE).whole()) {
            return firewood() ? List.of(new ItemStack(wood.getBlock(), state.getValue(EmberBlock.COUNT)))
                    : Block.getDrops(wood, level, worldPosition, housed());
        }
        BlockState into = firewood() ? null : state.getValue(EmberBlock.STAGE) == EmberBlock.Stage.COOLING ? wood : Charring.charred(wood);
        if (into != null) {
            return Block.getDrops(into, level, worldPosition, housed());
        }
        if (flares()) {
            return List.of();
        }
        double done = Math.max((double) charred / ticks(ModConfigs.getGameplay().getCharcoalSeconds()), CORE * burnt / burnTicks());
        int coals = (int) (Math.round(pieces(state) * left()) * Math.min(1.0, done) / Math.max(1, ModConfigs.getGameplay().getFirewoodPerCharcoal())
                + (pieces(state) == 0 ? 0.0 : random.nextDouble()));
        List<ItemStack> left = new ArrayList<>();
        left.add(new ItemStack(Hearths.item("ash")));
        if (coals > 0) {
            left.add(new ItemStack(Items.CHARCOAL, coals));
        }
        return left;
    }

    private void crumble(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        int most = firewood() ? FirewoodBlock.rows(state.getValue(EmberBlock.COUNT)) : wood.is(BlockTags.LOGS_THAT_BURN) ? 2 : 1;
        boolean leaves = !flares() || random.nextInt(LIGHT_ASH_ONE_IN) == 0;
        level.setBlockAndUpdate(pos, leaves ? ((HeapBlock) Hearths.block("ash_layer")).heaped(1 + random.nextInt(most)) : Blocks.AIR.defaultBlockState());
        Collapse.around(level, pos);
    }

    private void turnToCharcoal(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        int each = Math.max(1, ModConfigs.getGameplay().getFirewoodPerCharcoal());
        int left = (int) Math.round(pieces(state) * left());
        int coals = left / each + (random.nextInt(each) < left % each ? 1 : 0);
        if (coals == 0) {
            crumble(level, pos, state, random);
        } else {
            level.setBlockAndUpdate(pos, ((HeapBlock) Hearths.block("charcoal_pile")).heaped(coals));
        }
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(BURNING, wood);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        BlockEntity inner = housed();
        if (inner != null) {
            CompoundTag shown = inner.getUpdateTag(registries);
            BuiltInRegistries.BLOCK_ENTITY_TYPE.getResourceKey(inner.getType()).ifPresent(type -> shown.putString("id", type.identifier().toString()));
            output.store("Kept", CompoundTag.CODEC, shown);
        }
        return output.buildResult();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        wood = input.read("Wood", BlockState.CODEC).orElse(wood);
        kept = input.read("Kept", CompoundTag.CODEC).orElse(null);
        housed = null;
        twin = input.read("Twin", Direction.CODEC).orElse(null);
        origin = input.read("Origin", BlockPos.CODEC).orElse(worldPosition);
        last = input.getLongOr("Last", -1);
        age = input.getIntOr("Age", 0);
        charred = input.getIntOr("Charred", 0);
        burnt = input.getIntOr("Burnt", 0);
        spent = input.getBooleanOr("Spent", false);
        if (level != null) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Wood", BlockState.CODEC, wood);
        output.storeNullable("Kept", CompoundTag.CODEC, kept);
        output.storeNullable("Twin", Direction.CODEC, twin);
        output.store("Origin", BlockPos.CODEC, origin);
        output.putLong("Last", last);
        output.putInt("Age", age);
        output.putInt("Charred", charred);
        output.putInt("Burnt", burnt);
        output.putBoolean("Spent", spent);
    }
}
