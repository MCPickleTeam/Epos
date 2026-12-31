package net.picklejar.ignemadferrum.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public record Perch(BlockPos foot, Direction wall, int height) {
    private static final int LOWEST = 2;
    private static final int HIGHEST = 16;
    private static final int BARE = 5;
    private static final int BODY = 2;
    private static final float HIDES = 0.75F;

    public static @Nullable Perch find(PathfinderMob mob, BlockPos at, int radius) {
        Level level = mob.level();
        List<Perch> trees = new ArrayList<>();
        List<Perch> walls = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 1, radius))) {
            if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
                continue;
            }
            BlockPos base = pos.immutable();
            List<Perch> found = level.getBlockState(base).is(BlockTags.LOGS) ? trees : walls;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int height = height(level, base, side, mob.getRandom());
                if (height >= LOWEST) {
                    found.add(new Perch(base.relative(side), side.getOpposite(), height));
                }
            }
        }
        List<Perch> found = walls.isEmpty() || !trees.isEmpty() && mob.getRandom().nextBoolean() ? trees : walls;
        return found.isEmpty() ? null : found.get(mob.getRandom().nextInt(found.size()));
    }

    static @Nullable Perch beside(Blindling mob, LivingEntity prey, double wanted, int radius) {
        Level level = mob.level();
        List<Perch> found = new ArrayList<>();
        BlockPos at = mob.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 1, radius))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(BlockTags.LOGS)) {
                continue;
            }
            BlockPos base = pos.immutable();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int height = height(level, base, side, mob.getRandom());
                if (height >= LOWEST) {
                    found.add(new Perch(base.relative(side), side.getOpposite(), height));
                }
            }
        }
        return found.stream().min(Comparator.comparingDouble(perch -> off(perch.centre(), prey, wanted)
                + perch.centre().distanceTo(mob.position()) * 0.3)).orElse(null);
    }

    static @Nullable Perch across(Blindling mob, LivingEntity prey, double wanted, int radius) {
        Level level = mob.level();
        List<Perch> found = new ArrayList<>();
        BlockPos at = mob.blockPosition().above();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, 0, -radius), at.offset(radius, 0, radius))) {
            if (!level.isLoaded(pos) || !level.getBlockState(pos).is(BlockTags.LOGS)) {
                continue;
            }
            BlockPos root = pos.immutable();
            for (int i = 0; i < HIGHEST + BODY && level.getBlockState(root.below()).is(BlockTags.LOGS); i++) {
                root = root.below();
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos foot = root.relative(side);
                int height = Math.min(reach(level, root, side), at.getY() - 1 - foot.getY());
                double away = Vec3.atBottomCenterOf(foot).subtract(mob.position()).horizontalDistance();
                if (height >= LOWEST && away > 2 && away <= radius) {
                    found.add(new Perch(foot, side.getOpposite(), height));
                }
            }
        }
        double now = off(mob.position(), prey, wanted);
        return found.stream().filter(perch -> off(perch.centre(), prey, wanted) + 1.5 < now)
                .sorted(Comparator.comparingDouble(perch -> off(perch.centre(), prey, wanted))).limit(16)
                .filter(perch -> mob.clears(perch.centre().with(Direction.Axis.Y, perch.top()))).findFirst().orElse(null);
    }

    @Nullable Perch turned(Blindling mob, LivingEntity prey) {
        BlockPos root = foot.relative(wall);
        Perch best = null;
        double least = centre().distanceTo(prey.position()) - 0.4;
        for (Direction side : new Direction[] {wall.getClockWise(), wall.getCounterClockWise()}) {
            Perch to = new Perch(root.relative(side), side.getOpposite(), Math.min(height, reach(mob.level(), root, side)));
            double off = to.centre().distanceTo(prey.position());
            if (to.height >= LOWEST && height - to.height < 2 && off < least) {
                least = off;
                best = to;
            }
        }
        return best;
    }

    static @Nullable BlockPos bush(Blindling mob, LivingEntity prey, double wanted, int radius) {
        Level level = mob.level();
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-radius, -1, -radius), at.offset(radius, 1, radius))) {
            double off = off(Vec3.atBottomCenterOf(pos), prey, wanted);
            if (off < least && level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.LEAVES) && open(level, pos.above())
                    && level.getBlockState(pos.below()).isSolid() && !level.getBlockState(pos.below()).is(BlockTags.LEAVES)) {
                least = off;
                best = pos.immutable();
            }
        }
        return best;
    }

    private static double off(Vec3 at, LivingEntity prey, double wanted) {
        return Math.abs(prey.position().subtract(at).horizontalDistance() - wanted);
    }

    private static int reach(Level level, BlockPos wall, Direction side) {
        BlockPos foot = wall.relative(side);
        if (!level.getBlockState(foot.below()).isSolid() || level.getBlockState(foot.below()).is(BlockTags.LEAVES)) {
            return 0;
        }
        int free = 0;
        while (free < HIGHEST + BODY && holds(level, wall.above(free), side) && open(level, foot.above(free))) {
            free++;
        }
        return free - BODY;
    }

    private static int height(Level level, BlockPos wall, Direction side, RandomSource random) {
        BlockPos foot = wall.relative(side);
        if (!level.getBlockState(foot.below()).isSolid() || level.getBlockState(foot.below()).is(BlockTags.LEAVES)) {
            return 0;
        }
        int free = 0;
        int crown = -1;
        while (free < HIGHEST + BODY && holds(level, wall.above(free), side) && open(level, foot.above(free))) {
            if (crown < 0 && level.getBlockState(foot.above(free)).is(BlockTags.LEAVES)) {
                crown = free;
            }
            free++;
        }
        int top = free - BODY;
        if (crown >= 0 && top >= crown - 1 && random.nextFloat() < HIDES) {
            int lowest = Math.max(LOWEST, crown);
            return top <= lowest ? top : lowest + random.nextInt(Math.min(3, top - lowest + 1));
        }
        return Math.min(top, crown < 0 ? BARE : Math.max(LOWEST, crown - BODY));
    }

    private static boolean holds(Level level, BlockPos pos, Direction side) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, side);
    }

    private static boolean open(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(BlockTags.LEAVES) || level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getFluidState(pos).isEmpty();
    }

    public Vec3 centre() {
        return Vec3.atBottomCenterOf(foot);
    }

    public double top() {
        return foot.getY() + height;
    }

    public boolean stands(Level level, double y) {
        return holds(level, BlockPos.containing(foot.getX(), y + 1, foot.getZ()).relative(wall), wall.getOpposite());
    }
}
