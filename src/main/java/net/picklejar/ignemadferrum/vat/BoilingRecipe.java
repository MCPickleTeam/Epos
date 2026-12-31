package net.picklejar.ignemadferrum.vat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

public record BoilingRecipe(SizedFluidIngredient fluid, ItemStackTemplate result, int seconds) implements Recipe<VatInput> {
    public static final MapCodec<BoilingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedFluidIngredient.CODEC.fieldOf("fluid").forGetter(BoilingRecipe::fluid),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(BoilingRecipe::result),
            Codec.intRange(1, Integer.MAX_VALUE / 20).fieldOf("seconds").forGetter(BoilingRecipe::seconds)).apply(instance, BoilingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BoilingRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedFluidIngredient.STREAM_CODEC, BoilingRecipe::fluid,
            ItemStackTemplate.STREAM_CODEC, BoilingRecipe::result,
            ByteBufCodecs.VAR_INT, BoilingRecipe::seconds,
            BoilingRecipe::new);

    @Override
    public boolean matches(VatInput input, Level level) {
        return fluid.test(input.fluid());
    }

    @Override
    public ItemStack assemble(VatInput input) {
        ItemStack made = result.create();
        made.setCount(Math.min(made.getMaxStackSize(), made.getCount() * (input.fluid().getAmount() / fluid.amount())));
        return made;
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
    public RecipeSerializer<BoilingRecipe> getSerializer() {
        return Vats.BOILING_SERIALIZER.get();
    }

    @Override
    public RecipeType<BoilingRecipe> getType() {
        return Vats.BOILING_RECIPE.get();
    }
}
