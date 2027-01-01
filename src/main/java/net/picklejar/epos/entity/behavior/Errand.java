package net.picklejar.epos.entity.behavior;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.picklejar.epos.entity.Captivity;
import net.picklejar.epos.entity.Person;
import org.jspecify.annotations.Nullable;

abstract class Errand extends Goal {
    private static final int THINKS_EVERY = 30;
    private static final int SEARCHES_EVERY = 1200;
    private static final int GIVES_UP = 3;
    private static final int HIGH = 5;
    private static final int CLOSE = 2;
    private static final double REACH = 2.5;
    private static final long DAY = 24000;

    protected final Person person;
    private final double speed;
    private final int within;
    private final Set<BlockPos> unreachable = new HashSet<>();
    private List<BlockPos> known = List.of();
    private int searchesAt;
    private int again;
    private int tries;
    private boolean failed;
    protected boolean there;
    protected @Nullable BlockPos place;

    Errand(Person person, double speed, int within) {
        this.person = person;
        this.speed = speed;
        this.within = within;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    protected abstract boolean suits(BlockState state);

    protected abstract @Nullable BlockPos choose(List<BlockPos> places);

    protected abstract boolean due();

    protected abstract void arrive();

    protected abstract boolean busy();

    protected abstract int rests();

    protected ServerLevel level() {
        return getServerLevel(person);
    }

    private boolean calm() {
        return person.getTarget() == null && !person.afraid() && !Captivity.bound(person);
    }

    static long hour(Person person, int apart) {
        return Math.floorMod(person.level().getDefaultClockTime() - Math.floorMod(person.getUUID().hashCode(), apart), DAY);
    }

    static boolean between(long hour, int from, int to) {
        return from <= to ? hour >= from && hour < to : hour >= from || hour < to;
    }

    @Override
    public boolean canUse() {
        if (person.tickCount < again || !person.hasHome() || !calm() || !due() || person.getRandom().nextInt(reducedTickDelay(THINKS_EVERY)) != 0) {
            return false;
        }
        if (person.tickCount >= searchesAt) {
            searchesAt = person.tickCount + SEARCHES_EVERY;
            unreachable.clear();
            known = around(level(), person.getHomePosition(), within, this::suits);
        }
        place = choose(known.stream().filter(pos -> !unreachable.contains(pos) && level().isLoaded(pos) && suits(level().getBlockState(pos))).toList());
        return place != null;
    }

    static List<BlockPos> around(ServerLevel level, BlockPos center, int within, Predicate<BlockState> suits) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos least = center.offset(-within, -HIGH, -within);
        BlockPos most = center.offset(within, HIGH, within);
        SectionPos.betweenClosedStream(least.getX() >> 4, least.getY() >> 4, least.getZ() >> 4, most.getX() >> 4, most.getY() >> 4, most.getZ() >> 4).forEach(part -> {
            LevelChunk chunk = level.getChunkSource().getChunkNow(part.x(), part.z());
            int index = level.getSectionIndexFromSectionY(part.y());
            if (chunk == null || index < 0 || index >= chunk.getSections().length) {
                return;
            }
            LevelChunkSection section = chunk.getSection(index);
            if (section.hasOnlyAir() || !section.maybeHas(suits)) {
                return;
            }
            for (BlockPos pos : BlockPos.betweenClosed(Math.max(least.getX(), part.minBlockX()), Math.max(least.getY(), part.minBlockY()), Math.max(least.getZ(), part.minBlockZ()),
                    Math.min(most.getX(), part.maxBlockX()), Math.min(most.getY(), part.maxBlockY()), Math.min(most.getZ(), part.maxBlockZ()))) {
                if (suits.test(chunk.getBlockState(pos))) {
                    found.add(pos.immutable());
                }
            }
        });
        found.sort((one, two) -> Double.compare(one.distSqr(center), two.distSqr(center)));
        return found;
    }

    @Override
    public void start() {
        there = false;
        failed = false;
        tries = 0;
        walk();
    }

    private void walk() {
        if (near()) {
            return;
        }
        Path path = person.getNavigation().createPath(place, CLOSE);
        if (path == null || !path.canReach() || tries++ >= GIVES_UP || !person.getNavigation().moveTo(path, speed)) {
            failed = true;
            unreachable.add(place);
        }
    }

    private boolean near() {
        return Mth.lengthSquared(person.getX() - place.getX() - 0.5, person.getZ() - place.getZ() - 0.5) < REACH * REACH
                && Math.abs(person.getY() - place.getY()) < 2 && open();
    }

    private boolean open() {
        BlockHitResult hit = level().clip(new ClipContext(person.getEyePosition(), Vec3.atLowerCornerWithOffset(place, 0.5, 0.1, 0.5), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, person));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().distManhattan(place) <= 1 && !level().getBlockState(hit.getBlockPos()).isCollisionShapeFullBlock(level(), hit.getBlockPos())
                || hit.getBlockPos().equals(place);
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return !failed && place != null && calm() && due();
    }

    @Override
    public void tick() {
        if (there) {
            failed = !busy();
        } else if (person.getNavigation().isDone()) {
            if (near()) {
                there = true;
                arrive();
            } else {
                walk();
            }
        }
    }

    @Override
    public void stop() {
        person.getNavigation().stop();
        again = person.tickCount + (there ? rests() : THINKS_EVERY);
        there = false;
    }
}
