package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class Dread extends Goal {
    private static final int LOOKS_EVERY = 6;
    private static final int REMEMBERS = 160;
    private static final double HEARS_WITHIN = 4.0;
    private static final double SEES_AHEAD = 0.35;
    private static final double RUN = 1.25;

    private final Person mob;
    private @Nullable LivingEntity feared;
    private int noticed;
    private long until;

    public Dread(Person mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        NpcRecipes.Fear fear = mob.fear();
        if (fear == null || fights(fear) || mob.getRandom().nextInt(reducedTickDelay(LOOKS_EVERY)) != 0) {
            return false;
        }
        LivingEntity seen = notice(fear);
        if (seen == null) {
            noticed = 0;
            return false;
        }
        feared = seen;
        return ++noticed > 2;
    }

    private boolean fights(NpcRecipes.Fear fear) {
        return mob.getTarget() != null && fear.of(mob.getTarget());
    }

    private @Nullable LivingEntity notice(NpcRecipes.Fear fear) {
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(fear.within()),
                        other -> other != mob && other.isAlive() && fear.of(other) && notices(other, fear.within())).stream()
                .min((one, two) -> Double.compare(mob.distanceToSqr(one), mob.distanceToSqr(two))).orElse(null);
    }

    private boolean notices(LivingEntity other, double within) {
        double distance = mob.distanceTo(other);
        if (distance > within || other instanceof Gesture.Performer performer && performer.lurking() || !mob.getSensing().hasLineOfSight(other)) {
            return false;
        }
        Vec3 to = other.getEyePosition().subtract(mob.getEyePosition()).normalize();
        return distance < HEARS_WITHIN || distance <= within * other.getVisibilityPercent(mob) && mob.getHeadLookAngle().dot(to) > SEES_AHEAD;
    }

    @Override
    public void start() {
        until = mob.level().getGameTime() + REMEMBERS;
        mob.getNavigation().stop();
    }

    @Override
    public boolean canContinueToUse() {
        NpcRecipes.Fear fear = mob.fear();
        return feared != null && feared.isAlive() && fear != null && !fights(fear) && mob.level().getGameTime() < until;
    }

    @Override
    public void tick() {
        NpcRecipes.Fear fear = mob.fear();
        if (fear != null && mob.distanceTo(feared) < fear.within() && mob.getSensing().hasLineOfSight(feared)) {
            until = mob.level().getGameTime() + REMEMBERS;
        }
        if (mob.getNavigation().isDone()) {
            flee(mob, feared);
        }
    }

    private static void flee(PathfinderMob mob, LivingEntity from) {
        Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, from.position());
        if (away != null && from.distanceToSqr(away) > Mth.square(from.distanceTo(mob))) {
            mob.getNavigation().moveTo(away.x, away.y, away.z, RUN);
        }
    }

    @Override
    public void stop() {
        feared = null;
        noticed = 0;
        mob.getNavigation().stop();
    }
}
