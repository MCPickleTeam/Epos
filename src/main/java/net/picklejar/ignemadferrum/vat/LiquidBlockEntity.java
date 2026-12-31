package net.picklejar.ignemadferrum.vat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.picklejar.ignemadferrum.item.Carrying;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public abstract class LiquidBlockEntity extends BlockEntity implements Carrying.Load {
    protected final Tank tank = new Tank();
    protected int progress;

    protected final class Tank extends FluidStacksResourceHandler {
        private Tank() {
            super(1, 0);
        }

        @Override
        protected int getCapacity(int index, FluidResource resource) {
            return LiquidBlockEntity.this.capacity();
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return takesLiquid();
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return takesLiquid() ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        protected void onContentsChanged(int index, FluidStack before) {
            progress = 0;
            changed();
        }
    }

    protected abstract List<ItemStack> inside();

    @Override
    public List<Component> load() {
        List<Component> lines = new ArrayList<>();
        if (!liquid().isEmpty()) {
            lines.add(VatBlockEntity.holds(liquid()));
        }
        inside().stream().filter(stack -> !stack.isEmpty())
                .forEach(stack -> lines.add(Component.translatable("container.shulkerBox.itemCount", stack.getHoverName(), stack.getCount())));
        return lines;
    }

    protected LiquidBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract int capacity();

    protected abstract boolean takesLiquid();

    public Tank tank() {
        return tank;
    }

    public FluidStack liquid() {
        return FluidUtil.getStack(tank, 0);
    }

    public float filled() {
        return Math.min(1, (float) liquid().getAmount() / Math.max(1, capacity()));
    }

    protected void liquid(FluidStack now) {
        tank.set(0, FluidResource.of(now), now.getAmount());
    }

    protected void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Liquid").ifPresent(tank::deserialize);
        progress = input.getIntOr("Progress", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        tank.serialize(output.child("Liquid"));
        output.putInt("Progress", progress);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        return output.buildResult();
    }
}
