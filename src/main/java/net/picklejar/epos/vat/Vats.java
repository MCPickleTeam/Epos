package net.picklejar.epos.vat;

import java.util.stream.Stream;
import net.picklejar.epos.craft.SimpleCraft;
import net.picklejar.epos.smithing.QuickTool;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.picklejar.epos.Epos;
import dev.theroer.datacraft.neoforge.registry.BlockFactories;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

public final class Vats {
    public static final TagKey<Item> STIRS = TagKey.create(Registries.ITEM, id("stirs"));
    public static final TagKey<Fluid> SEALS = TagKey.create(Registries.FLUID, id("seals"));
    private static final int THICK = 6000;
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Epos.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Epos.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Epos.MODID);
    private static final DeferredRegister<RecipeType<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_TYPE, Epos.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Epos.MODID);
    private static final Map<Liquid, Supplier<Fluid>> STILL = new EnumMap<>(Liquid.class);
    private static final Map<Liquid, Supplier<Fluid>> FLOWING = new EnumMap<>(Liquid.class);

    public static final Supplier<BlockEntityType<VatBlockEntity>> VAT_ENTITY = ENTITIES.register("vat", () -> new BlockEntityType<>(VatBlockEntity::new, Set.of(block("vat"))));
    public static final Supplier<BlockEntityType<KettleBlockEntity>> KETTLE_ENTITY = ENTITIES.register("kettle", () -> new BlockEntityType<>(KettleBlockEntity::new, Set.of(block("copper_kettle"), block("bronze_kettle"))));
    public static final Supplier<RecipeType<VatRecipe>> VAT_RECIPE = RECIPES.register("vat", RecipeType::simple);
    public static final Supplier<RecipeType<BoilingRecipe>> BOILING_RECIPE = RECIPES.register("boiling", RecipeType::simple);
    public static final Supplier<RecipeSerializer<VatRecipe>> VAT_SERIALIZER = SERIALIZERS.register("vat", () -> new RecipeSerializer<>(VatRecipe.CODEC, VatRecipe.STREAM_CODEC));
    public static final Supplier<RecipeSerializer<BoilingRecipe>> BOILING_SERIALIZER = SERIALIZERS.register("boiling",
            () -> new RecipeSerializer<>(BoilingRecipe.CODEC, BoilingRecipe.STREAM_CODEC));

    private static volatile RecipeMap received = RecipeMap.EMPTY;

    static {
        for (Liquid liquid : Liquid.values()) {
            Supplier<FluidType> type = TYPES.register(liquid.id(), () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("fluid." + Epos.MODID + "." + liquid.id()).viscosity(liquid.thick() ? THICK : FluidType.BUCKET_VOLUME)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL).sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
            BaseFlowingFluid.Properties properties = new BaseFlowingFluid.Properties(type, () -> fluid(liquid), () -> FLOWING.get(liquid).get())
                    .bucket(() -> BuiltInRegistries.ITEM.getValue(id(liquid.id() + "_bucket")));
            STILL.put(liquid, FLUIDS.register(liquid.id(), () -> new BaseFlowingFluid.Source(properties)));
            FLOWING.put(liquid, FLUIDS.register("flowing_" + liquid.id(), () -> new BaseFlowingFluid.Flowing(properties)));
        }
    }

    private Vats() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Epos.MODID, path);
    }

    private static Block block(String path) {
        return BuiltInRegistries.BLOCK.getValue(id(path));
    }

    public static Fluid fluid(Liquid liquid) {
        return STILL.get(liquid).get();
    }

    public static Fluid flowing(Liquid liquid) {
        return FLOWING.get(liquid).get();
    }

    public static void register(IEventBus modEventBus) {
        BuiltInRegistries.BLOCK.addAlias(id("quench_tub"), id("vat"));
        BuiltInRegistries.ITEM.addAlias(id("quench_tub"), id("vat"));
        BlockFactories.register("epos:vat", (entry, properties) -> new VatBlock(properties));
        BlockFactories.register("epos:kettle", (entry, properties) -> new KettleBlock(properties));
        ItemFactories.register("epos:liquid_bucket", (entry, properties) -> new BucketItem(
                fluid(Liquid.valueOf(entry.id().replace("_bucket", "").toUpperCase(java.util.Locale.ROOT))), properties.craftRemainder(Items.BUCKET)));
        List.of(TYPES, FLUIDS, ENTITIES, RECIPES, SERIALIZERS).forEach(register -> register.register(modEventBus));
        modEventBus.addListener((RegisterDataMapTypesEvent event) -> event.register(Dripping.MAP));
        modEventBus.addListener(net.picklejar.epos.compat.CreateLink::register);
        modEventBus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, VAT_ENTITY.get(), (vat, side) -> vat.tank());
            event.registerBlockEntity(Capabilities.Fluid.BLOCK, KETTLE_ENTITY.get(), (kettle, side) -> kettle.tank());
        });
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> event.sendRecipes(VAT_RECIPE.get(), BOILING_RECIPE.get(), RecipeType.CRAFTING));
    }

    public static void receive(RecipeMap recipes) {
        received = recipes;
    }

    private static <R extends Recipe<VatInput>> List<R> recipes(Level level, RecipeType<R> type) {
        RecipeMap all = level instanceof ServerLevel server ? server.recipeAccess().recipeMap() : received;
        Collection<RecipeHolder<R>> found = all.byType(type);
        return found.stream().map(RecipeHolder::value).toList();
    }

    public static List<VatRecipe> vatRecipes(Level level) {
        return recipes(level, VAT_RECIPE.get()).stream().filter(recipe -> net.picklejar.epos.settings.Features.allows(recipe.when())).toList();
    }

    public static List<SimpleCraft> simpleCrafts(Level level) {
        return recipes(RecipeType.CRAFTING, level).filter(SimpleCraft.class::isInstance).map(SimpleCraft.class::cast).toList();
    }

    public static List<QuickTool> quickTools(Level level) {
        return recipes(RecipeType.CRAFTING, level).filter(QuickTool.class::isInstance).map(QuickTool.class::cast).toList();
    }

    private static Stream<Recipe<?>> recipes(RecipeType<?> type, Level level) {
        RecipeMap all = level instanceof ServerLevel server ? server.recipeAccess().recipeMap() : received;
        return all.values().stream().map(RecipeHolder::value).filter(recipe -> recipe.getType() == type).map(recipe -> (Recipe<?>) recipe);
    }

    public static List<BoilingRecipe> boilingRecipes(Level level) {
        return recipes(level, BOILING_RECIPE.get());
    }

    static boolean soaks(Level level, ItemStack stack) {
        return vatRecipes(level).stream().anyMatch(recipe -> recipe.items().stream().anyMatch(item -> item.ingredient().test(stack)));
    }

    static boolean holdsLiquid(ItemStack stack) {
        return ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM) != null;
    }
}
