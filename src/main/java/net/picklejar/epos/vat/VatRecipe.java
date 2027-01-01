package net.picklejar.epos.vat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.picklejar.epos.craft.FrameWork;

import java.util.List;
import java.util.Optional;

public record VatRecipe(SizedFluidIngredient fluid, List<SizedIngredient> items, Optional<FluidStackTemplate> liquid,
                        List<ItemStackTemplate> results, int seconds, float early, String when) implements Recipe<VatInput> {
    public static final MapCodec<VatRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedFluidIngredient.CODEC.fieldOf("fluid").forGetter(VatRecipe::fluid),
            SizedIngredient.NESTED_CODEC.listOf(0, VatBlockEntity.SLOTS).optionalFieldOf("items", List.of()).forGetter(VatRecipe::items),
            FluidStackTemplate.CODEC.optionalFieldOf("result_fluid").forGetter(VatRecipe::liquid),
            ItemStackTemplate.CODEC.listOf(0, VatBlockEntity.SLOTS).optionalFieldOf("results", List.of()).forGetter(VatRecipe::results),
            Codec.intRange(0, Integer.MAX_VALUE / 20).optionalFieldOf("seconds", 0).forGetter(VatRecipe::seconds),
            Codec.floatRange(0, 1).optionalFieldOf("early", 1F).forGetter(VatRecipe::early),
            FrameWork.WHEN.optionalFieldOf("when", "").forGetter(VatRecipe::when)).apply(instance, VatRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, VatRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedFluidIngredient.STREAM_CODEC, VatRecipe::fluid,
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), VatRecipe::items,
            ByteBufCodecs.optional(FluidStackTemplate.STREAM_CODEC), VatRecipe::liquid,
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list()), VatRecipe::results,
            ByteBufCodecs.VAR_INT, VatRecipe::seconds,
            ByteBufCodecs.FLOAT, VatRecipe::early,
            ByteBufCodecs.STRING_UTF8, VatRecipe::when,
            VatRecipe::new);

    public boolean stirred() {
        return seconds == 0;
    }

    public boolean begun(VatInput input) {
        return fluid.ingredient().test(input.fluid()) && items.stream().allMatch(item -> input.count(item.ingredient()) > 0);
    }

    public int portions(VatInput input) {
        int enough = items.stream().mapToInt(item -> input.count(item.ingredient()) / item.count()).min().orElse(Integer.MAX_VALUE);
        int filled = input.fluid().getAmount() / fluid.amount();
        int whole = Mth.positiveCeilDiv(input.fluid().getAmount(), fluid.amount());
        return liquid.isPresent() ? enough >= whole ? whole : 0 : Math.min(filled, enough);
    }

    public int lacks(VatInput input, SizedIngredient item) {
        int portions = liquid.isPresent() ? Mth.positiveCeilDiv(input.fluid().getAmount(), fluid.amount()) : 1;
        return Math.max(0, portions * item.count() - input.count(item.ingredient()));
    }

    public FluidStack liquid(FluidStack from, int portions) {
        if (liquid.isEmpty()) {
            return from.copyWithAmount(Math.max(0, from.getAmount() - portions * fluid.amount()));
        }
        int amount = (int) ((long) from.getAmount() * liquid.get().amount() / fluid.amount());
        return amount == 0 ? FluidStack.EMPTY : liquid.get().withAmount(amount).create();
    }

    @Override
    public boolean matches(VatInput input, Level level) {
        return begun(input) && portions(input) > 0;
    }

    @Override
    public ItemStack assemble(VatInput input) {
        return results.isEmpty() ? ItemStack.EMPTY : results.getFirst().create();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public RecipeSerializer<VatRecipe> getSerializer() {
        return Vats.VAT_SERIALIZER.get();
    }

    @Override
    public RecipeType<VatRecipe> getType() {
        return Vats.VAT_RECIPE.get();
    }
}
