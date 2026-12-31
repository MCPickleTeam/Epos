package net.picklejar.ignemadferrum.fire;

import it.unimi.dsi.fastutil.HashCommon;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.portal.PortalShape;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.UseItemOnBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.timing.model.BlockPredicates;
import net.picklejar.ignemadferrum.wood.FirewoodBlock;
import org.jspecify.annotations.Nullable;

public final class Burning {
    public static final TagKey<Block> NEVER_BURNS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "never_burns"));
    public static final TagKey<Block> NEVER_GLOWS = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "never_glows"));
    private static final float GLOWS_UP_TO = 5.0F;
    private static final int GLOW_ONE_IN = 5;
    private static final int GLOWING_ONE_OF = 2;
    public static final TagKey<Block> LEAVES_ASH = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "leaves_ash"));
    public static final TagKey<Block> CHARRED_WOOD = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "charred_wood"));
    public static final TagKey<Block> BURNS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "burns"));
    public static final TagKey<Block> ONLY_SMOULDERS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "only_smoulders"));
    public static final BooleanProperty SMOULDERED = BooleanProperty.create("smouldered");
    public static final TagKey<Item> SMOTHERS_FIRE =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smothers_fire"));
    private static final String VANILLA = "vanilla";
    private static final int FLARES_FROM = 30;
    private static final int STUBBORN_UP_TO = 5;
    private static final int STUBBORN_SLOWER = 2;
    private static final int SEARS_AT_ONCE = 150;
    private static final int SEARS_LEAST = 5;

    private Burning() {
    }

    public interface Paired {
        Direction toOther(BlockState state);
    }

    public static boolean ours() {
        return !VANILLA.equalsIgnoreCase(ModConfigs.getGameplay().getFireSpread());
    }

    public static boolean burns(BlockGetter level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !(state.getBlock() instanceof EmberBlock) && !state.is(NEVER_BURNS) && !state.getValueOrElse(SMOULDERED, false)
                && (state.is(BURNS) || state.ignitedByLava() || state.isFlammable(level, pos, Direction.UP));
    }

    public static boolean flares(BlockGetter level, BlockPos pos, BlockState state) {
        return flimsy(level, pos, state) || state.getFireSpreadSpeed(level, pos, Direction.UP) >= FLARES_FROM;
    }

    static boolean glows(BlockGetter level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        return !state.isAir() && state.getFluidState().isEmpty() && hardness >= 0 && hardness <= GLOWS_UP_TO && !state.is(NEVER_GLOWS)
                && !(state.getBlock() instanceof EmberBlock) && !(state.getBlock() instanceof FallingBlock) && !state.is(ONLY_SMOULDERS) && !state.hasBlockEntity()
                && !state.isSignalSource() && twin(state) == null && !flimsy(level, pos, state) && !burns(level, pos, state);
    }

    static void glow(ServerLevel level, BlockPos pos, BlockPos origin) {
        if (!ours() || level.getRandom().nextInt(GLOW_ONE_IN) != 0 || Math.floorMod(HashCommon.mix(pos.asLong()), GLOWING_ONE_OF) != 0) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (glows(level, pos, state) && !BlockPredicates.isWorkstation(level, pos) && reaches(level, pos, origin)) {
            Set<Direction> open = EmberBlock.open(level, pos);
            if (!open.isEmpty() && !EmberBlock.wet(level, pos, open)) {
                EmberBlockEntity.glow(level, pos, state, origin);
            }
        }
    }

    static boolean stubborn(BlockGetter level, BlockPos pos, BlockState state) {
        int burns = state.getFlammability(level, pos, Direction.UP);
        return burns > 0 && burns <= STUBBORN_UP_TO;
    }

    public static boolean flimsy(BlockGetter level, BlockPos pos, BlockState state) {
        return state.getCollisionShape(level, pos).isEmpty();
    }

    static @Nullable Direction twin(BlockState state) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        }
        if (state.getBlock() instanceof BedBlock) {
            return BedBlock.getConnectedDirection(state);
        }
        return state.getBlock() instanceof Paired paired ? paired.toOther(state) : null;
    }

    static void heat(ServerLevel level, BlockPos pos, BlockPos origin) {
        BlockState state = level.getBlockState(pos);
        boolean firewood = state.getBlock() instanceof FirewoodBlock;
        if (state.getBlock() instanceof EmberBlock) {
            if (level.getBlockEntity(pos) instanceof EmberBlockEntity ember) {
                ember.rekindle(level, pos, state);
            }
        } else if (firewood && !state.is(NEVER_BURNS) || ours() && burns(level, pos, state) && reaches(level, pos, origin)) {
            boolean resists = !state.is(ONLY_SMOULDERS) && stubborn(level, pos, state) && level.getRandom().nextInt(STUBBORN_SLOWER) != 0
                    || !firewood && level.getRandom().nextDouble() >= ModConfigs.getGameplay().getLivingCatchChance() && Living.grows(level, pos, state);
            if (!resists && !EmberBlock.wet(level, pos, EmberBlock.open(level, pos))) {
                ignite(level, pos, state, origin);
            }
        }
    }

    private static boolean reaches(ServerLevel level, BlockPos pos, BlockPos origin) {
        return pos.closerThan(origin, ModConfigs.getGameplay().getFireReach()) && level.canSpreadFireAround(pos);
    }

    static void ignite(Level level, BlockPos pos, BlockState state, BlockPos origin) {
        if (state.getBlock() instanceof TntBlock) {
            state.onCaughtFire(level, pos, Direction.UP, null);
            level.removeBlock(pos, false);
        } else {
            EmberBlockEntity.kindle(level, pos, state, origin);
        }
    }

    public static void onLight(BlockEvent.BlockToolModificationEvent event) {
        BlockState state = event.getState();
        BlockPos pos = event.getPos();
        if (event.getItemAbility() != ItemAbilities.FIRESTARTER_LIGHT || !ours() || state.getBlock() instanceof FirewoodBlock
                || state.getBlock() instanceof TntBlock || !(event.getLevel() instanceof Level level) || !burns(level, pos, state)) {
            return;
        }
        if (event.isSimulated()) {
            event.setFinalState(Hearths.block("ember").defaultBlockState());
        } else {
            ignite(level, pos, state, pos);
            event.setFinalState(level.getBlockState(pos));
        }
    }

    public static boolean strikesFlame(Level level, BlockPos pos) {
        return !ours() || portal(level, pos).isPresent();
    }

    private static Optional<PortalShape> portal(Level level, BlockPos pos) {
        return level.dimension() == Level.OVERWORLD || level.dimension() == Level.NETHER
                ? PortalShape.findEmptyPortalShape(level, pos, Direction.Axis.X) : Optional.empty();
    }

    public static boolean refuses(Level level, BlockPos pos, BlockState state) {
        if (!state.is(BlockTags.FIRE) || !ours()) {
            return false;
        }
        if (level instanceof ServerLevel server) {
            Optional<PortalShape> portal = EventHooks.onTrySpawnPortal(server, pos, portal(server, pos));
            portal.ifPresentOrElse(shape -> shape.createPortalBlocks(server), () -> touch(server, pos));
        }
        return true;
    }

    private static void touch(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            if (level.isLoaded(next)) {
                heat(level, next, pos);
            }
        }
    }

    private static boolean takes(UseOnContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        BlockState lit = state.getToolModifiedState(context, ItemAbilities.FIRESTARTER_LIGHT, true);
        return lit != null && (lit != state || !(state.getBlock() instanceof EmberBlock));
    }

    public static boolean kindles(Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Hearths.lights(stack) || stack.getItem() instanceof FireDrillItem) {
            return false;
        }
        BlockState state = player.level().getBlockState(hit.getBlockPos());
        boolean opens = state.hasBlockEntity() && !(state.getBlock() instanceof EmberBlock) || state.hasProperty(BlockStateProperties.OPEN)
                || BlockPredicates.isWorkstation(player.level(), hit.getBlockPos()) || state.getBlock() instanceof BedBlock;
        return (!opens || player.isSecondaryUseActive()) && takes(new UseOnContext(player, hand, hit));
    }

    public static boolean kindled(ServerPlayer player, BlockHitResult hit) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (kindles(player, hand, hit)) {
                player.getItemInHand(hand).useOn(new UseOnContext(player, hand, hit));
                return true;
            }
        }
        return false;
    }

    public static void onStrike(UseItemOnBlockEvent event) {
        UseOnContext context = event.getUseOnContext();
        Level level = context.getLevel();
        if (event.getUsePhase() == UseItemOnBlockEvent.UsePhase.ITEM_AFTER_BLOCK && Hearths.lights(context.getItemInHand())
                && !strikesFlame(level, context.getClickedPos().relative(context.getClickedFace()))
                && !takes(context)) {
            event.cancelWithResult(InteractionResult.FAIL);
        }
    }

    public static boolean flicker(ServerLevel level, BlockPos pos) {
        if (!ours()) {
            return false;
        }
        level.removeBlock(pos, false);
        touch(level, pos);
        return true;
    }

    static void sear(ServerLevel level, BlockPos pos, BlockPos origin) {
        if (!ours() || !level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (burns(level, pos, state) && level.getRandom().nextInt(SEARS_AT_ONCE) < Math.max(SEARS_LEAST, state.getFireSpreadSpeed(level, pos, Direction.UP))) {
            heat(level, pos, origin);
        }
    }

    public static void scorch(ServerLevel level, BlockPos pos) {
        if (level.isLoaded(pos)) {
            Block scorched = level.getBlockState(pos).getBlock().builtInRegistryHolder().getData(Hearths.SCORCHES_INTO);
            if (scorched != null) {
                level.setBlockAndUpdate(pos, scorched.defaultBlockState());
            }
        }
    }
}
