package net.picklejar.ignemadferrum.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class WorkFrameBlockEntity extends BlockEntity {
    private ItemStack held = ItemStack.EMPTY;
    private int done;

    public WorkFrameBlockEntity(BlockPos pos, BlockState state) {
        super(FrameWork.ENTITY.get(), pos, state);
    }

    public ItemStack held() {
        return held;
    }

    FrameWork.@Nullable Work work() {
        return FrameWork.of(held, ((WorkFrameBlock) getBlockState().getBlock()).station());
    }

    boolean full() {
        FrameWork.Work work = work();
        return work != null && held.getCount() >= work.needs();
    }

    boolean takes(ItemStack stack) {
        FrameWork.Work work = FrameWork.of(stack, ((WorkFrameBlock) getBlockState().getBlock()).station());
        return work != null && done == 0 && (held.isEmpty() || ItemStack.isSameItemSameComponents(held, stack)) && held.getCount() < work.needs();
    }

    void set(ItemStack stack, int strokes) {
        held = stack;
        done = strokes;
        setChanged();
        if (level != null) {
            FrameWork.Work work = work();
            int stage = work == null || !full() ? 0 : 1 + Math.min(2, done * 3 / work.strokes());
            level.setBlock(worldPosition, getBlockState().setValue(WorkFrameBlock.STAGE, stage), 3);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    int done() {
        return done;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        held = input.read("Held", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        done = input.getIntOr("Done", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Held", ItemStack.OPTIONAL_CODEC, held);
        output.putInt("Done", done);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), held);
        }
    }
}
