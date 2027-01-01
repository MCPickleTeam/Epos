package net.picklejar.epos.craft;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.RecipeMatcher;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.epos.Epos;
import net.picklejar.epos.settings.Features;

import java.util.List;

/** A craft in the plain grid in place of work at a station. It works only while simple crafts are switched on. */
public final class SimpleCraft extends CustomRecipe {
    public static final MapCodec<SimpleCraft> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(SimpleCraft::ingredients),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)).apply(instance, SimpleCraft::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SimpleCraft> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), SimpleCraft::ingredients,
            ItemStackTemplate.STREAM_CODEC, recipe -> recipe.result,
            SimpleCraft::new);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Epos.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SimpleCraft>> SERIALIZER =
            SERIALIZERS.register("simple_craft", () -> new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC));

    private final List<Ingredient> ingredients;
    private final ItemStackTemplate result;

    public SimpleCraft(List<Ingredient> ingredients, ItemStackTemplate result) {
        this.ingredients = ingredients;
        this.result = result;
    }

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }

    public static boolean on() {
        return Features.on(Features.Feature.SIMPLE_CRAFTS);
    }

    public List<Ingredient> ingredients() {
        return ingredients;
    }

    public ItemStack make() {
        return result.create();
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (!on() || input.ingredientCount() != ingredients.size()) {
            return false;
        }
        return RecipeMatcher.findMatches(input.items().stream().filter(item -> !item.isEmpty()).toList(), ingredients) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return make();
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.create(ingredients);
    }

    @Override
    public RecipeSerializer<SimpleCraft> getSerializer() {
        return SERIALIZER.get();
    }
}
