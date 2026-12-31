package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class FireFright extends Goal {
    private static final int LOOKS_EVERY = 10;
    private static final int UP = 3;
    private static final int RUNS = 60;
    private static final int GUARDS = 4;
    private static final double RUN = 1.35;

    private final PathfinderMob mob;
    private final Temper.Fire fire;
    private @Nullable Vec3 source;
    private int left;
    private int guardedAt = -LOOKS_EVERY;
    private boolean guarded;

    FireFright(PathfinderMob mob, Temper.Fire fire) {
        this.mob = mob;
        this.fire = fire;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    static boolean guards(PathfinderMob mob, LivingEntity target) {
        for (WrappedGoal goal : mob.goalSelector.getAvailableGoals()) {
            if (goal.getGoal() instanceof FireFright fright) {
                return fright.guards(target);
            }
        }
        return false;
    }

    private boolean guards(LivingEntity target) {
        if (mob.tickCount - guardedAt >= LOOKS_EVERY) {
            guardedAt = mob.tickCount;
            guarded = carries(target) || flame(target.blockPosition(), GUARDS) != null;
        }
        return guarded;
    }

    private boolean carries(LivingEntity who) {
        return fire.held().contains(who.getMainHandItem().typeHolder()) || fire.held().contains(who.getOffhandItem().typeHolder());
    }

    private @Nullable Vec3 flame(BlockPos at, int radius) {
        Level level = mob.level();
        for (BlockPos pos : BlockPos.withinManhattan(at, radius, UP, radius)) {
            BlockState state = level.isLoaded(pos) ? level.getBlockState(pos) : null;
            if (state != null && fire.blocks().contains(state.typeHolder()) && state.getLightEmission(level, pos) > 0) {
                return Vec3.atCenterOf(pos);
            }
        }
        return null;
    }

    private @Nullable Vec3 near() {
        LivingEntity bearer = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(fire.within()),
                        who -> who != mob && who.isAlive() && !who.isSpectator() && carries(who) && mob.getSensing().hasLineOfSight(who)).stream()
                .min((one, two) -> Double.compare(mob.distanceToSqr(one), mob.distanceToSqr(two))).orElse(null);
        return bearer != null ? bearer.position() : flame(mob.blockPosition(), (int) fire.within());
    }

    @Override
    public boolean canUse() {
        if (mob.getRandom().nextInt(reducedTickDelay(LOOKS_EVERY)) != 0) {
            return false;
        }
        source = near();
        return source != null;
    }

    @Override
    public void start() {
        left = RUNS;
        mob.getNavigation().stop();
    }

    @Override
    public boolean canContinueToUse() {
        return source != null && left > 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        left--;
        if (left % LOOKS_EVERY == 0) {
            Vec3 again = near();
            if (again != null) {
                source = again;
                left = Math.max(left, RUNS / 2);
            }
        }
        if (mob.getNavigation().isDone()) {
            Vec3 away = DefaultRandomPos.getPosAway(mob, 12, 6, source);
            if (away != null) {
                mob.getNavigation().moveTo(away.x, away.y, away.z, RUN);
            }
        }
    }

    @Override
    public void stop() {
        source = null;
        mob.getNavigation().stop();
    }
}
