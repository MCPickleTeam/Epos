package net.picklejar.ignemadferrum.client;

import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import org.jspecify.annotations.Nullable;

public final class CrownModel extends DelegateBlockStateModel {
    private static final Direction[] SIDES = Direction.values();
    private static final int ALL_SIDES = (1 << SIDES.length) - 1;

    private CrownModel(BlockStateModel whole) {
        super(whole);
    }

    public static void wrap(ModelEvent.ModifyBakingResult event) {
        event.getBakingResult().blockStateModels().replaceAll((state, model) -> state.getBlock() instanceof LeavesBlock ? new CrownModel(model) : model);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int first = parts.size();
        super.collectParts(level, pos, state, random, parts);
        int leaves = 0;
        int covered = 0;
        int deep = -1;
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (Direction side : SIDES) {
            BlockState next = level.getBlockState(near.setWithOffset(pos, side));
            int bit = 1 << side.ordinal();
            if (next.getBlock() instanceof LeavesBlock) {
                leaves |= bit;
                covered |= bit;
            } else if (next.isSolidRender()) {
                covered |= bit;
            }
        }
        if (leaves == 0) {
            return;
        }
        for (int i = first; i < parts.size(); i++) {
            BlockStateModelPart part = parts.get(i);
            boolean bushy = !part.getQuads(null).isEmpty();
            if (!bushy && deep < 0) {
                deep = deep(level, pos, leaves);
            }
            int hidden = bushy ? leaves : deep;
            if (hidden != 0) {
                parts.set(i, new Trimmed(part, hidden, bushy && covered == ALL_SIDES));
            }
        }
    }

    private static int deep(BlockAndTintGetter level, BlockPos pos, int leaves) {
        int deep = 0;
        BlockPos.MutableBlockPos leaf = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos near = new BlockPos.MutableBlockPos();
        for (Direction side : SIDES) {
            int bit = 1 << side.ordinal();
            if ((leaves & bit) != 0 && buried(level, leaf.setWithOffset(pos, side), side.getOpposite(), near)) {
                deep |= bit;
            }
        }
        return deep;
    }

    private static boolean buried(BlockAndTintGetter level, BlockPos leaf, Direction back, BlockPos.MutableBlockPos near) {
        for (Direction side : SIDES) {
            if (side != back) {
                BlockState next = level.getBlockState(near.setWithOffset(leaf, side));
                if (!(next.getBlock() instanceof LeavesBlock) && !next.isSolidRender()) {
                    return false;
                }
            }
        }
        return true;
    }

    private record Trimmed(BlockStateModelPart whole, int hidden, boolean buried) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) {
            return side == null ? buried ? List.of() : whole.getQuads(null) : (hidden & 1 << side.ordinal()) != 0 ? List.of() : whole.getQuads(side);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return whole.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return whole.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return whole.particleMaterial();
        }

        @Override
        public int materialFlags() {
            return whole.materialFlags();
        }
    }
}
