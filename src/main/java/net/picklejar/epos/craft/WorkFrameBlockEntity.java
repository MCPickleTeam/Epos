package net.picklejar.epos.craft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.picklejar.epos.common.config.ModConfigs;
import net.picklejar.epos.settings.Features;
import net.picklejar.epos.smithing.Quality;
import net.picklejar.epos.smithing.Smithing;
import org.jspecify.annotations.Nullable;

public class WorkFrameBlockEntity extends BlockEntity {
    private static final int EVERY = 20;
    private ItemStack held = ItemStack.EMPTY;
    private int done;
    private @Nullable HidePatches hide;

    public WorkFrameBlockEntity(BlockPos pos, BlockState state) {
        super(FrameWork.ENTITY.get(), pos, state);
    }

    public ItemStack held() {
        return held;
    }

    public @Nullable HidePatches hide() {
        return hide;
    }

    FrameWork.@Nullable Way way() {
        FrameWork.Work work = ((WorkFrameBlock) getBlockState().getBlock()).station().equals(FrameWork.HIDE_FRAME) ? work() : null;
        return work == null ? null : work.way();
    }

    int dryingLeft() {
        FrameWork.Work work = work();
        return work == null ? 0 : Math.max(0, dryTicks(work) - done);
    }

    private static int dryTicks(FrameWork.Work work) {
        return (int) Math.max(EVERY, Math.round(work.seconds() * 20 * ModConfigs.getTiming().getFiberDryTime()));
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, WorkFrameBlockEntity frame) {
        if ((level.getGameTime() + pos.asLong()) % EVERY != 0 || frame.way() != FrameWork.Way.DRY || !frame.full()
                || level.isRainingAt(pos) || level.isRainingAt(pos.above())) {
            return;
        }
        frame.done += EVERY * (level.getBiome(pos).value().getBaseTemperature() > 1.0F ? 2 : 1);
        frame.setChanged();
        if (frame.dryingLeft() == 0) {
            frame.set(frame.made(0), 0);
        }
    }

    ItemStack made(int level) {
        FrameWork.Work work = work();
        ItemStack made = new ItemStack(work.result(), work.count());
        if (hide != null && hide.careful()) {
            Quality.set(made, grade(level));
        } else if (held.has(Smithing.QUALITY.get())) {
            Quality.set(made, Quality.of(held));
        }
        return made;
    }

    ItemStack released() {
        ItemStack off = held.copy();
        if (hide != null && hide.harm() > 0) {
            Quality.set(off, grade(0));
        }
        return off;
    }

    int grade(int level) {
        int worth = hide == null ? Quality.DEFAULT : hide.worth(level);
        return Quality.middle(Quality.grade(held.has(Smithing.QUALITY.get()) ? Math.min(worth, Quality.of(held)) : worth));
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
        FrameWork.Way way = way();
        if (way == null || way == FrameWork.Way.DRY || !full()) {
            hide = null;
        } else if (hide == null) {
            hide = new HidePatches(way == FrameWork.Way.SCRAPE && Features.on(Features.Feature.HIDE_DETAIL));
        }
        setChanged();
        if (level != null) {
            FrameWork.Work work = work();
            int stage = work == null || !full() ? 0 : way != null ? 1 + way.ordinal() : 1 + Math.min(2, done * 3 / work.strokes());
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
        hide = input.getIntArray("Wear").map(wear -> new HidePatches(input.getBooleanOr("Careful", false), wear)).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store("Held", ItemStack.OPTIONAL_CODEC, held);
        output.putInt("Done", done);
        if (hide != null) {
            output.putBoolean("Careful", hide.careful());
            output.putIntArray("Wear", hide.saved());
        }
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
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), released());
        }
    }
}
