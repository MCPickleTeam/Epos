package net.picklejar.ignemadferrum.fire;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jspecify.annotations.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public class HearthBlockEntity extends CampfireBlockEntity {
    public static final int MAX_BRUSHWOOD = 4;

    private int brushwood = 1;
    private final List<HearthLay.Piece> laid = new ArrayList<>();
    public final long[] placedAt = new long[HearthLay.CELLS];
    public final long[] servedAt = new long[HearthLay.SIDES];
    private boolean synced;
    private int burnLeft;
    private int smolder;
    private int embers;
    private boolean tended;

    public HearthBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    @Override
    public BlockEntityType<?> getType() {
        return Hearths.HEARTH_ENTITY.get();
    }

    public int brushwood() {
        return brushwood;
    }

    public List<HearthLay.Piece> laid() {
        return laid;
    }

    public boolean hot() {
        return smolder > 0 || getBlockState().getValue(CampfireBlock.LIT) || getBlockState().getValue(HearthBlock.EMBERS);
    }

    public boolean smouldering() {
        return smolder > 0;
    }

    public int used() {
        int used = 0;
        for (HearthLay.Piece piece : laid) {
            Hearths.Fuel fuel = Hearths.fuel(piece.stack());
            used += fuel == null ? 1 : fuel.size();
        }
        return used;
    }

    public boolean addBrushwood() {
        if (brushwood >= MAX_BRUSHWOOD) {
            return false;
        }
        brushwood++;
        catchFire();
        changed();
        return true;
    }

    public boolean add(ItemStack stack, int side) {
        Hearths.Fuel fuel = Hearths.fuel(stack);
        if (fuel == null || used() + fuel.size() > ModConfigs.getGameplay().getHearthCapacity()) {
            return false;
        }
        lay(stack.copyWithCount(1), side);
        catchFire();
        changed();
        return true;
    }

    private void lay(ItemStack stack, int side) {
        laid.add(new HearthLay.Piece(stack, HearthLay.cellFor(laid, stack, side)));
    }

    public boolean gives(HearthLay.Aim aim) {
        return !getItems().get(aim.food()).isEmpty() || !hot() && (aim.onFuel() || aim.onTwigs() && brushwood > 1);
    }

    public ItemStack takeFuel(HearthLay.Aim aim) {
        if (hot()) {
            return ItemStack.EMPTY;
        }
        if (aim.onFuel()) {
            HearthLay.Piece top = HearthLay.topOf(laid, aim.cell());
            laid.remove(top);
            changed();
            return top.stack();
        }
        if (aim.onTwigs() && brushwood > 1) {
            brushwood--;
            changed();
            return new ItemStack(Hearths.item("brushwood"));
        }
        return ItemStack.EMPTY;
    }

    public void disturb() {
        if (tended) {
            tended = false;
            catchFire();
            changed();
        }
    }

    private void catchFire() {
        if (level != null && getBlockState().getValue(HearthBlock.EMBERS) && nextFuel()) {
            embers = 0;
            level.setBlock(worldPosition, getBlockState().setValue(CampfireBlock.LIT, true).setValue(HearthBlock.EMBERS, false), 3);
            level.playSound(null, worldPosition, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 1.3F);
        }
    }

    private static final int SCORCH_TICKS = 40;

    private static boolean fireHour(ServerLevel level) {
        int hour = (int) ((level.getDefaultClockTime() / 1000 + 6) % 24);
        return ModConfigs.getGameplay().getVillageFireHours().stream().map(hours -> hours.split("-"))
                .anyMatch(hours -> hour >= Integer.parseInt(hours[0].trim()) && hour < Integer.parseInt(hours[1].trim()));
    }

    private void tend(ServerLevel level, BlockPos pos, BlockState state) {
        boolean lit = state.getValue(CampfireBlock.LIT);
        if (!lit && !state.getValue(HearthBlock.EMBERS)) {
            tended = false;
            changed();
        } else if (level.getGameTime() % 100 == 0 && lit != fireHour(level)) {
            level.setBlock(pos, state.setValue(CampfireBlock.LIT, !lit).setValue(HearthBlock.EMBERS, lit), 3);
        }
    }

    private java.util.@Nullable UUID kindler;

    public boolean kindle(net.minecraft.world.entity.@Nullable Entity who) {
        if (getBlockState().getValue(CampfireBlock.LIT) || getBlockState().getValue(HearthBlock.EMBERS) || smolder > 0 || getBlockState().getValue(CampfireBlock.WATERLOGGED)) {
            return false;
        }
        smolder = Math.max(1, ModConfigs.getGameplay().getHearthSmolderSeconds() * 20);
        kindler = who == null ? null : who.getUUID();
        changed();
        return true;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private boolean nextFuel() {
        if (brushwood > 0) {
            brushwood--;
            burnLeft = ModConfigs.getGameplay().getHearthBrushwoodBurnSeconds() * 20;
            return true;
        }
        if (!laid.isEmpty()) {
            Hearths.Fuel fuel = Hearths.fuel(laid.removeLast().stack());
            burnLeft = fuel == null ? 600 : fuel.burnTicks();
            return true;
        }
        return false;
    }

    private final int[] progress = new int[4];
    private final int[] cookTime = new int[4];
    private final boolean[] recipe = new boolean[4];

    public boolean placeFood(ServerLevel level, @Nullable LivingEntity source, ItemStack stack, int slot,
            RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> check) {
        if (!getItems().get(slot).isEmpty() || Doneness.of(stack) == Doneness.BURNT) {
            return false;
        }
        var config = ModConfigs.getGameplay();
        Optional<RecipeHolder<CampfireCookingRecipe>> found = check.getRecipeFor(new SingleRecipeInput(stack), level);
        if (found.isEmpty() && !stack.has(DataComponents.FOOD)) {
            return false;
        }
        int base = found.map(r -> r.value().cookingTime()).orElse(config.getHearthFoodSeconds() * 20);
        cookTime[slot] = Math.max(1, (int) Math.round(base * config.getHearthCookingMultiplier()));
        recipe[slot] = found.isPresent();
        boolean done = found.isEmpty() && (Doneness.of(stack) == Doneness.COOKED || Doneness.cookedResult(level, stack));
        progress[slot] = done ? cookTime[slot] : 0;
        getItems().set(slot, stack.consumeAndReturn(1, source));
        level.gameEvent(GameEvent.BLOCK_CHANGE, worldPosition, GameEvent.Context.of(source, getBlockState()));
        changed();
        return true;
    }

    public ItemStack takeFood(net.minecraft.world.entity.player.Player player, int slot) {
        ItemStack item = getItems().get(slot);
        if (item.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (progress[slot] >= cookTime[slot] && cookTime[slot] > 0 && Doneness.of(item) != Doneness.BURNT) {
            net.picklejar.ignemadferrum.guide.Guide.did(player, "cooked");
        }
        getItems().set(slot, ItemStack.EMPTY);
        progress[slot] = 0;
        changed();
        return item;
    }

    public void cook(ServerLevel level, BlockPos pos, BlockState state,
            RecipeManager.CachedCheck<SingleRecipeInput, CampfireCookingRecipe> check) {
        boolean dirty = false;
        double burnAfter = ModConfigs.getGameplay().getHearthBurnAfter();
        for (int slot = 0; slot < getItems().size(); slot++) {
            ItemStack item = getItems().get(slot);
            if (item.isEmpty() || Doneness.of(item) == Doneness.BURNT) {
                continue;
            }
            dirty = true;
            int now = ++progress[slot];
            if (now == cookTime[slot]) {
                SingleRecipeInput input = new SingleRecipeInput(item);
                ItemStack done = recipe[slot]
                        ? check.getRecipeFor(input, level).map(r -> r.value().assemble(input)).orElse(item)
                        : Doneness.cook(item);
                getItems().set(slot, done);
                changed();
            } else if (now >= cookTime[slot] + Math.round(cookTime[slot] * burnAfter)) {
                getItems().set(slot, Doneness.burn(item));
                level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.8F);
                changed();
            }
        }
        if (dirty) {
            setChanged();
        }
    }

    public void cool() {
        for (int slot = 0; slot < progress.length; slot++) {
            if (progress[slot] > 0 && progress[slot] < cookTime[slot]) {
                progress[slot] = Math.max(0, progress[slot] - 2);
            }
        }
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, HearthBlockEntity hearth) {
        if (state.getValue(CampfireBlock.LIT) && level.getGameTime() % SCORCH_TICKS == 0) {
            Burning.scorch(level, pos.below());
            if (!hearth.tended) {
                Burning.sear(level, pos.below(), pos);
            }
        }
        if (hearth.smolder > 0) {
            if (state.getValue(CampfireBlock.LIT) || state.getValue(CampfireBlock.WATERLOGGED)) {
                hearth.smolder = 0;
                hearth.changed();
                return;
            }
            if (--hearth.smolder == 0) {
                List<Double> chances = ModConfigs.getGameplay().getHearthGoOutChance();
                double goOut = chances.isEmpty() ? 0 : chances.get(Math.clamp(hearth.brushwood - 1, 0, chances.size() - 1));
                if (level.getRandom().nextDouble() >= goOut && hearth.nextFuel()) {
                    level.setBlock(pos, state.setValue(CampfireBlock.LIT, true), 11);
                    if (hearth.kindler != null && level.getPlayerByUUID(hearth.kindler) instanceof net.minecraft.server.level.ServerPlayer player) {
                        net.picklejar.ignemadferrum.guide.Guide.did(player, "hearth_lit");
                    }
                    level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
                } else {
                    level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
                }
                hearth.changed();
            } else if (level.getGameTime() % 8 == 0) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5 + level.getRandom().nextGaussian() * 0.08, pos.getY() + 0.3,
                        pos.getZ() + 0.5 + level.getRandom().nextGaussian() * 0.08, 0, 0, 0.05, 0, 1.0);
            }
            return;
        }
        if (hearth.tended) {
            hearth.tend(level, pos, state);
            return;
        }
        if (state.getValue(HearthBlock.EMBERS)) {
            if (--hearth.embers <= 0) {
                level.setBlock(pos, Hearths.ashes(level.getRandom()), 3);
            }
            return;
        }
        if (!state.getValue(CampfireBlock.LIT)) {
            return;
        }
        if (--hearth.burnLeft <= 0) {
            if (hearth.nextFuel()) {
                hearth.changed();
                return;
            }
            hearth.burnLeft = 0;
            hearth.embers = ModConfigs.getGameplay().getHearthEmbersSeconds() * 20;
            level.setBlock(pos, hearth.embers > 0 ? state.setValue(CampfireBlock.LIT, false).setValue(HearthBlock.EMBERS, true)
                    : Hearths.ashes(level.getRandom()), 3);
            hearth.setChanged();
            return;
        }
        if (level.getGameTime() % 100 == 0) {
            hearth.setChanged();
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        int[] before = counts();
        super.loadAdditional(input);
        brushwood = input.getIntOr("Brushwood", 1);
        burnLeft = input.getIntOr("BurnLeft", 0);
        smolder = input.getIntOr("Smolder", 0);
        embers = input.getIntOr("Embers", 0);
        tended = input.getBooleanOr("Tended", false);
        input.getIntArray("IafProgress").ifPresent(a -> System.arraycopy(a, 0, progress, 0, Math.min(4, a.length)));
        input.getIntArray("IafCookTime").ifPresent(a -> System.arraycopy(a, 0, cookTime, 0, Math.min(4, a.length)));
        input.getIntArray("IafRecipe").ifPresent(a -> { for (int i = 0; i < Math.min(4, a.length); i++) recipe[i] = a[i] != 0; });
        laid.clear();
        int[] cells = input.getIntArray("FuelCells").orElse(new int[0]);
        List<ItemStack> fuel = input.read("Fuel", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < fuel.size(); i++) {
            if (cells.length == fuel.size() && cells[i] >= 0 && cells[i] < HearthLay.CELLS) {
                laid.add(new HearthLay.Piece(fuel.get(i), cells[i]));
            } else if (!fuel.get(i).isEmpty()) {
                lay(fuel.get(i), 0);
            }
        }
        int[] now = counts();
        for (int i = 0; i < now.length && synced; i++) {
            if (now[i] > before[i]) {
                (i < HearthLay.CELLS ? placedAt : servedAt)[i % HearthLay.CELLS] = System.currentTimeMillis();
            }
        }
        synced = true;
    }

    private int[] counts() {
        int[] counts = new int[HearthLay.CELLS + HearthLay.SIDES];
        laid.forEach(piece -> counts[piece.cell()]++);
        for (int slot = 0; slot < getItems().size(); slot++) {
            counts[HearthLay.CELLS + slot] = getItems().get(slot).isEmpty() ? 0 : 1;
        }
        return counts;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Brushwood", brushwood);
        output.putInt("BurnLeft", burnLeft);
        output.putInt("Smolder", smolder);
        output.putInt("Embers", embers);
        output.putBoolean("Tended", tended);
        output.putIntArray("IafProgress", progress);
        output.putIntArray("IafCookTime", cookTime);
        output.putIntArray("IafRecipe", new int[] {recipe[0] ? 1 : 0, recipe[1] ? 1 : 0, recipe[2] ? 1 : 0, recipe[3] ? 1 : 0});
        output.store("Fuel", ItemStack.OPTIONAL_CODEC.listOf(), laid.stream().map(HearthLay.Piece::stack).toList());
        output.putIntArray("FuelCells", laid.stream().mapToInt(HearthLay.Piece::cell).toArray());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        return output.buildResult();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !state.getValue(CampfireBlock.LIT) && !state.getValue(HearthBlock.EMBERS)) {
            for (int i = 0; i < brushwood; i++) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Hearths.item("brushwood")));
            }
            for (HearthLay.Piece piece : laid) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), piece.stack().copy());
            }
        }
    }
}
