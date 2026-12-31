package net.picklejar.ignemadferrum.vat;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.picklejar.ignemadferrum.combat.Exposure;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

import org.jspecify.annotations.Nullable;

import java.util.List;

public class KettleBlockEntity extends LiquidBlockEntity {
    private static final int EVERY = 20;
    private ItemStack made = ItemStack.EMPTY;

    public KettleBlockEntity(BlockPos pos, BlockState state) {
        super(Vats.KETTLE_ENTITY.get(), pos, state);
    }

    @Override
    public int capacity() {
        return ModConfigs.getGameplay().getKettleBuckets() * FluidType.BUCKET_VOLUME;
    }

    @Override
    protected boolean takesLiquid() {
        return made.isEmpty();
    }

    @Override
    protected List<ItemStack> inside() {
        return List.of(made);
    }

    public ItemStack made() {
        return made;
    }

    public ItemStack take() {
        ItemStack taken = made;
        made = ItemStack.EMPTY;
        changed();
        return taken;
    }

    private @Nullable BoilingRecipe recipe(Level level) {
        VatInput input = new VatInput(List.of(), liquid());
        return Vats.boilingRecipes(level).stream().filter(one -> one.matches(input, level)).findFirst().orElse(null);
    }

    private static int ticks(BoilingRecipe recipe) {
        return (int) Math.max(EVERY, Math.round(recipe.seconds() * EVERY * ModConfigs.getGameplay().getVatTime()));
    }

    public Component tell() {
        if (liquid().isEmpty()) {
            return Component.translatable("vat.epos.empty");
        }
        Component holds = VatBlockEntity.holds(liquid());
        BoilingRecipe recipe = level == null ? null : recipe(level);
        return recipe == null ? holds : level instanceof ServerLevel server && heated(server, worldPosition)
                ? Component.translatable("vat.epos.boils", holds, VatBlockEntity.clock(ticks(recipe) - progress)) : Component.translatable("vat.epos.heat", holds);
    }

    private static boolean heated(ServerLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(Exposure.WARMS) && below.getValueOrElse(BlockStateProperties.LIT, true);
    }

    public static void serverTick(ServerLevel level, BlockPos pos, KettleBlockEntity kettle) {
        if ((level.getGameTime() + pos.asLong()) % EVERY != 0 || kettle.liquid().isEmpty() || !heated(level, pos)) {
            return;
        }
        BoilingRecipe recipe = kettle.recipe(level);
        if (recipe == null) {
            return;
        }
        kettle.progress += EVERY;
        kettle.setChanged();
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.3F, 1.0F);
        if (kettle.progress >= ticks(recipe)) {
            FluidStack liquid = kettle.liquid();
            kettle.made = recipe.assemble(new VatInput(List.of(), liquid));
            kettle.liquid(liquid.copyWithAmount(liquid.getAmount() % recipe.fluid().amount()));
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        made = input.read("Made", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Made", ItemStack.OPTIONAL_CODEC, made);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !made.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 0.5, pos.getZ(), made);
        }
    }
}
