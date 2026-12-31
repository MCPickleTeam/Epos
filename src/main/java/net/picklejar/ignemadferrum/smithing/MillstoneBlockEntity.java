package net.picklejar.ignemadferrum.smithing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class MillstoneBlockEntity extends BlockEntity {
    public static final int MAX = 16;
    public static final float DEGREES = 0.3F;
    private static final float PUSH = 20;
    private static final float FASTEST = 64;
    private static final float SLOWS = 0.95F;
    private static final float STILL = 0.2F;
    private static final float WORKS = 16;
    private static final int RUMBLES = 40;
    private ItemStack input = ItemStack.EMPTY;
    private float progress;
    private float pushed;
    private float driven;
    private float angle;
    private float before;

    public MillstoneBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.MILLSTONE_ENTITY.get(), pos, state);
    }

    public ItemStack input() {
        return input;
    }

    public int add(ItemStack stack) {
        if (Milling.of(stack) == null || (!input.isEmpty() && !ItemStack.isSameItemSameComponents(input, stack))) {
            return 0;
        }
        int room = MAX - input.getCount();
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) {
            return 0;
        }
        if (input.isEmpty()) {
            input = stack.copyWithCount(moved);
        } else {
            input.grow(moved);
        }
        changed();
        return moved;
    }

    public ItemStack takeAll() {
        ItemStack out = input;
        input = ItemStack.EMPTY;
        progress = 0;
        changed();
        return out;
    }

    void turn() {
        if (level != null) {
            level.blockEvent(worldPosition, getBlockState().getBlock(), 1, 0);
        }
    }

    public float angle(float partial) {
        return net.minecraft.util.Mth.lerp(partial, before, angle);
    }

    public static void tick(net.minecraft.world.level.Level level, BlockPos pos, BlockState state, MillstoneBlockEntity mill) {
        if (!level.isClientSide()) {
            float driven = Turning.at(level, pos.above(), net.minecraft.core.Direction.DOWN);
            if (driven != mill.driven) {
                mill.driven = driven;
                mill.changed();
            }
        }
        mill.pushed = mill.pushed < STILL ? 0 : mill.pushed * SLOWS;
        float speed = mill.pushed + mill.driven;
        if (level.isClientSide()) {
            mill.before = mill.angle % 360;
            mill.angle = mill.before + speed * DEGREES;
        } else if (speed != 0 && !mill.input.isEmpty()) {
            if (mill.driven != 0 && level.getGameTime() % RUMBLES == 0) {
                level.playSound(null, pos, net.minecraft.sounds.SoundEvents.GRINDSTONE_USE, net.minecraft.sounds.SoundSource.BLOCKS, 0.25F, 0.5F);
            }
            mill.grind(Math.abs(speed) / WORKS);
        }
    }

    private void grind(float work) {
        Milling.Grind grind = Milling.of(input);
        if (grind == null || level == null) {
            return;
        }
        progress += work;
        setChanged();
        if (progress >= grind.time()) {
            progress = 0;
            input.shrink(1);
            for (ItemStack out : grind.roll(level.getRandom())) {
                if (level.getBlockState(worldPosition.above()).isAir()) {
                    Block.popResource(level, worldPosition.above(), out);
                } else {
                    Block.popResourceFromFace(level, worldPosition, net.minecraft.core.Direction.Plane.HORIZONTAL.getRandomDirection(level.getRandom()), out);
                }
            }
            if (input.isEmpty()) {
                input = ItemStack.EMPTY;
            }
            changed();
        }
    }

    @Override
    public boolean triggerEvent(int id, int data) {
        if (id == 1) {
            pushed = Math.max(pushed, Math.min(FASTEST, pushed + PUSH));
            return true;
        }
        return super.triggerEvent(id, data);
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        input = in.read("Input", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        progress = in.getFloatOr("Progress", 0);
        driven = in.getFloatOr("Driven", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("Input", ItemStack.OPTIONAL_CODEC, input);
        out.putFloat("Progress", progress);
        out.putFloat("Driven", driven);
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

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !input.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY() + 0.5, pos.getZ(), input);
        }
    }
}
