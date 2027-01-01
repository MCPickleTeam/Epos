package net.picklejar.epos.vat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Smithing;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public class VatBlockEntity extends LiquidBlockEntity {
    public static final int SLOTS = 4;
    private static final int EVERY = 20;
    private static final int MINUTE = 60;
    private static final int UNDERDONE = 50;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    public VatBlockEntity(BlockPos pos, BlockState state) {
        super(Vats.VAT_ENTITY.get(), pos, state);
    }

    @Override
    public int capacity() {
        return ModConfigs.getGameplay().getVatBuckets() * FluidType.BUCKET_VOLUME;
    }

    @Override
    protected boolean takesLiquid() {
        return !closed();
    }

    public boolean closed() {
        return getBlockState().getValue(VatBlock.CLOSED);
    }

    @Override
    protected List<ItemStack> inside() {
        return items;
    }

    public List<ItemStack> items() {
        return items;
    }

    public boolean empty() {
        return liquid().isEmpty() && items.stream().allMatch(ItemStack::isEmpty);
    }

    private VatInput input() {
        return new VatInput(items, liquid());
    }

    private @Nullable VatRecipe recipe(Predicate<VatRecipe> fits) {
        VatInput input = input();
        return level == null || input.fluid().isEmpty() ? null : Vats.vatRecipes(level).stream().filter(recipe -> recipe.begun(input) && fits.test(recipe))
                .max(Comparator.comparingInt((VatRecipe recipe) -> recipe.portions(input) > 0 ? 1 : 0).thenComparingInt(recipe -> recipe.items().size())).orElse(null);
    }

    public boolean put(ItemStack stack) {
        int before = stack.getCount();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < SLOTS && !stack.isEmpty(); i++) {
                ItemStack there = items.get(i);
                if (pass == 0 && !there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack)) {
                    int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                    there.grow(moved);
                    stack.shrink(moved);
                } else if (pass == 1 && there.isEmpty()) {
                    items.set(i, stack.split(stack.getMaxStackSize()));
                }
            }
        }
        if (stack.getCount() == before) {
            return false;
        }
        progress = 0;
        changed();
        return true;
    }

    void spend(int amount) {
        FluidStack left = liquid().copy();
        left.shrink(amount);
        liquid(left);
    }

    private float share(VatRecipe recipe) {
        return Math.min(1, (float) progress / ticks(recipe));
    }

    private boolean early(@Nullable VatRecipe recipe) {
        return recipe != null && !recipe.stirred() && recipe.early() < 1 && recipe.portions(input()) > 0 && share(recipe) >= recipe.early();
    }

    public ItemStack take() {
        VatRecipe soaking = recipe(slow -> !slow.stirred());
        if (level instanceof ServerLevel server && early(soaking)) {
            finish(server, soaking, Math.round(UNDERDONE * (1 - share(soaking))));
        }
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!items.get(i).isEmpty()) {
                ItemStack taken = items.set(i, ItemStack.EMPTY);
                progress = 0;
                changed();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    public Component stir(ServerLevel level) {
        VatRecipe ready = recipe(VatRecipe::stirred);
        if (ready != null && ready.portions(input()) > 0) {
            finish(level, ready, 0);
        }
        return tell();
    }

    public Component tell() {
        FluidStack liquid = liquid();
        if (liquid.isEmpty()) {
            return Component.translatable("vat.epos.empty");
        }
        Component holds = holds(liquid);
        VatRecipe recipe = recipe(any -> true);
        if (recipe == null) {
            return holds;
        }
        if (recipe.portions(input()) == 0) {
            return recipe.items().stream().filter(item -> recipe.lacks(input(), item) > 0).findFirst().map(item -> lacking(holds, recipe, item))
                    .orElseGet(() -> Component.translatable("vat.epos.little", holds));
        }
        if (recipe.stirred()) {
            return Component.translatable("vat.epos.stir", holds);
        }
        return Component.translatable(closed() ? "vat.epos.left" : early(recipe) ? "vat.epos.early" : progress > 0 ? "vat.epos.paused" : "vat.epos.close", holds,
                clock(ticks(recipe) - progress));
    }

    static Component holds(FluidStack liquid) {
        return Component.translatable("vat.epos.holds", liquid.getHoverName(),
                String.format(Locale.ROOT, "%.2f", (double) liquid.getAmount() / FluidType.BUCKET_VOLUME).replaceAll("\\.?0+$", ""));
    }

    static String clock(int ticks) {
        int left = Math.max(1, ticks / EVERY);
        return String.format(Locale.ROOT, "%d:%02d", left / MINUTE, left % MINUTE);
    }

    private Component lacking(Component holds, VatRecipe recipe, SizedIngredient item) {
        Component name = items.stream().filter(stack -> !stack.isEmpty() && item.ingredient().test(stack)).findFirst().map(ItemStack::getHoverName).orElse(Component.empty());
        return Component.translatable("vat.epos.lacks", holds, name, recipe.lacks(input(), item));
    }

    private static int ticks(VatRecipe recipe) {
        return (int) Math.max(EVERY, Math.round(recipe.seconds() * EVERY * ModConfigs.getGameplay().getVatTime()));
    }

    private void finish(ServerLevel level, VatRecipe recipe, int worse) {
        VatInput input = input();
        int portions = recipe.portions(input);
        int[] sums = new int[portions];
        int[] graded = new int[portions];
        for (SizedIngredient item : recipe.items()) {
            int left = item.count() * portions;
            for (int i = 0; i < SLOTS && left > 0; i++) {
                ItemStack stack = items.get(i);
                if (!stack.isEmpty() && item.ingredient().test(stack)) {
                    int used = Math.min(left, stack.getCount());
                    if (stack.has(Smithing.QUALITY.get())) {
                        for (int unit = left - used; unit < left; unit++) {
                            sums[unit / item.count()] += Quality.of(stack);
                            graded[unit / item.count()]++;
                        }
                    }
                    left -= used;
                    stack.shrink(used);
                    if (stack.isEmpty()) {
                        items.set(i, ItemStack.EMPTY);
                    }
                }
            }
        }
        liquid(recipe.liquid(input.fluid(), portions));
        for (ItemStackTemplate result : recipe.results()) {
            for (ItemStack made : made(result, sums, graded, worse)) {
                if (!put(made) || !made.isEmpty()) {
                    Block.popResource(level, worldPosition.above(), made);
                }
            }
        }
        level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.4F, 0.8F);
        changed();
    }

    private static List<ItemStack> made(ItemStackTemplate result, int[] sums, int[] graded, int worse) {
        List<ItemStack> piles = new ArrayList<>();
        for (int portion = 0; portion < sums.length; portion++) {
            ItemStack made = result.create();
            if (graded[portion] > 0 || worse > 0) {
                int quality = (graded[portion] > 0 ? sums[portion] / graded[portion] : Quality.DEFAULT) - worse;
                Quality.set(made, Quality.middle(Quality.grade(Math.max(0, quality))));
            }
            ItemStack last = piles.stream().filter(pile -> ItemStack.isSameItemSameComponents(pile, made)
                    && pile.getCount() + made.getCount() <= pile.getMaxStackSize()).findFirst().orElse(null);
            if (last == null) {
                piles.add(made);
            } else {
                last.grow(made.getCount());
            }
        }
        return piles;
    }

    public static void serverTick(ServerLevel level, BlockPos pos, BlockState state, VatBlockEntity vat) {
        if (!vat.closed() || (level.getGameTime() + pos.asLong()) % EVERY != 0) {
            return;
        }
        VatRecipe recipe = vat.recipe(slow -> !slow.stirred());
        if (recipe == null || recipe.portions(vat.input()) == 0) {
            return;
        }
        vat.progress += EVERY;
        vat.setChanged();
        if (vat.progress >= ticks(recipe)) {
            vat.finish(level, recipe, 0);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        List<ItemStack> saved = input.read("Items", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        for (int i = 0; i < SLOTS; i++) {
            items.set(i, i < saved.size() ? saved.get(i) : ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Items", ItemStack.OPTIONAL_CODEC.listOf(), items);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !state.getValue(VatBlock.CLOSED)) {
            Containers.dropContents(level, pos, items);
        }
    }
}
