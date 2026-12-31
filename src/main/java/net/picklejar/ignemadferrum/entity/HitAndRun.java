package net.picklejar.ignemadferrum.entity;

import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.MobSwing;
import org.jspecify.annotations.Nullable;

final class HitAndRun extends Goal {
    private static final double FARTHEST = 9.0;
    private static final double FARTHEST_FROM_ABOVE = 12.0;
    private static final double NEAREST = 3.0;
    private static final double KEEPS_OFF = 11.0;
    private static final double HIGHEST_LEAP = 3.0;
    private static final double CLAW = 2.4;
    private static final int CROUCH = 10;
    private static final double RUN = 1.25;
    private static final double PAST = 0.5;
    private static final int PERCH_RADIUS = 10;
    private static final float PERCH_CHANCE = 0.45F;
    private static final int ACROSS = 9;
    private static final int CLIMBS_EVERY = 30;
    private static final double ACROSS_TO = 5;

    private enum Phase { CIRCLE, UP, WAIT, CROUCH, FLY, RETREAT }

    private final Blindling mob;
    private Phase phase = Phase.CIRCLE;
    private int left;
    private int turning = 1;
    private int clawAgain;
    private boolean landed;
    private @Nullable Perch perch;

    HitAndRun(Blindling mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return mob.getTarget() != null && mob.getTarget().isAlive();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse() || phase == Phase.FLY;
    }

    @Override
    public boolean isInterruptable() {
        return phase != Phase.FLY;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        clawAgain = 0;
        if (mob.perched() && mob.perch() != null) {
            perch = mob.perch();
            enter(Phase.WAIT, 60);
            return;
        }
        turning = mob.getRandom().nextBoolean() ? 1 : -1;
        enter(Phase.CIRCLE, 5 + mob.getRandom().nextInt(25));
    }

    @Override
    public void stop() {
        mob.letGo();
        mob.perform(Gesture.NONE);
        mob.getNavigation().stop();
        phase = Phase.CIRCLE;
    }

    private void enter(Phase next, int ticks) {
        phase = next;
        left = ticks;
    }

    @Override
    public void tick() {
        LivingEntity target = mob.getTarget();
        if (target == null) {
            if (phase == Phase.FLY) {
                fly(null);
            }
            return;
        }
        left--;
        clawAgain--;
        switch (phase) {
            case CIRCLE -> circle(target);
            case UP -> goUp();
            case WAIT -> waitAbove(target);
            case CROUCH -> crouch(target);
            case FLY -> fly(target);
            case RETREAT -> retreat(target);
        }
    }

    private void circle(LivingEntity target) {
        mob.getLookControl().setLookAt(target, 30, 30);
        double distance = mob.distanceTo(target);
        if (distance < CLAW && claw(target)) {
            return;
        }
        if (FireFright.guards(mob, target)) {
            if (mob.getNavigation().isDone()) {
                Encounter.around(mob, target, turning, KEEPS_OFF + mob.getRandom().nextDouble() * 3, 1);
            }
            return;
        }
        double above = target.getY() - mob.getY();
        if (left <= 0 && above < HIGHEST_LEAP && distance <= FARTHEST && distance >= NEAREST && mob.onGround() && !someoneFlies(target)
                && mob.getSensing().hasLineOfSight(target)) {
            mob.getNavigation().stop();
            mob.perform(Gesture.CROUCH);
            MobSwing.warn(mob, target, AttackDirection.TOP, CROUCH + mob.flight(target));
            enter(Phase.CROUCH, CROUCH);
            return;
        }
        if (distance > FARTHEST_FROM_ABOVE && above < HIGHEST_LEAP && mob.onGround() && mob.tickCount % CLIMBS_EVERY == 0
                && mob.getRandom().nextFloat() < PERCH_CHANCE) {
            perch = Perch.beside(mob, target, ACROSS_TO, ACROSS - 3);
            if (perch != null) {
                mob.getNavigation().stop();
                enter(Phase.UP, 100);
                return;
            }
        }
        if (distance > FARTHEST || above >= HIGHEST_LEAP) {
            if (mob.getNavigation().isDone() || left % 10 == 0) {
                mob.getNavigation().moveTo(target, RUN);
            }
        } else if (mob.getNavigation().isDone()) {
            Encounter.around(mob, target, turning, 5 + mob.getRandom().nextDouble() * 2.5, RUN);
        }
    }

    private boolean claw(LivingEntity target) {
        if (clawAgain > 0) {
            return false;
        }
        boolean struck = MobSwing.directional(target) ? MobSwing.swipe(mob, target)
                : mob.level() instanceof net.minecraft.server.level.ServerLevel level && mob.doHurtTarget(level, target);
        if (struck) {
            mob.getNavigation().stop();
            clawAgain = 40;
            enter(Phase.RETREAT, 46);
        }
        return struck;
    }

    private boolean someoneFlies(LivingEntity target) {
        return !mob.level().getEntitiesOfClass(Blindling.class, mob.getBoundingBox().inflate(16), other -> other != mob
                && other.getTarget() == target && (other.performing() == Gesture.CROUCH || other.performing() == Gesture.LEAP)).isEmpty();
    }

    private void crouch(LivingEntity target) {
        mob.getNavigation().stop();
        mob.lookAt(target, 30, 30);
        mob.setYBodyRot(mob.getYRot());
        if (left <= 0) {
            leap(target);
        }
    }

    private void leap(LivingEntity target) {
        mob.leapAt(target);
        landed = false;
        enter(Phase.FLY, 40);
    }

    private void fly(@Nullable LivingEntity target) {
        int flown = 40 - left;
        if (target == null) {
            left--;
        } else if (!landed && flown >= 2 && mob.getBoundingBox().inflate(0.35).intersects(target.getBoundingBox())) {
            landed = true;
            MobSwing.land(mob, target, AttackDirection.TOP);
            Vec3 on = Vec3.directionFromRotation(0, mob.getYRot());
            mob.setDeltaMovement(on.x * PAST, Math.min(mob.getDeltaMovement().y, -0.12), on.z * PAST);
            mob.needsSync = true;
        }
        if (flown > 3 && (mob.onGround() || mob.isInWater()) || left <= 0) {
            mob.perform(Gesture.NONE);
            enter(Phase.RETREAT, landed ? 35 : 55);
        }
    }

    private void retreat(LivingEntity target) {
        if (left > 30 && !landed) {
            return;
        }
        if (mob.getNavigation().isDone() || left == 30) {
            Encounter.wander(mob, target, 1.35);
        }
        if (left > 0) {
            return;
        }
        landed = false;
        turning = mob.getRandom().nextBoolean() ? 1 : -1;
        perch = mob.getRandom().nextFloat() < PERCH_CHANCE ? Perch.find(mob, target.blockPosition(), PERCH_RADIUS) : null;
        if (perch != null) {
            enter(Phase.UP, 360);
        } else {
            enter(Phase.CIRCLE, 25 + mob.getRandom().nextInt(50));
        }
    }

    private void goUp() {
        if (left <= 0 || perch == null) {
            mob.letGo();
            enter(Phase.CIRCLE, 10);
            return;
        }
        if (Perching.reach(mob, perch, RUN) && mob.climb(perch, true)) {
            enter(Phase.WAIT, 100);
        }
    }

    private void waitAbove(LivingEntity target) {
        if (mob.flying()) {
            return;
        }
        perch = mob.perch();
        if (perch == null || !perch.stands(mob.level(), mob.getY())) {
            mob.letGo();
            enter(Phase.CIRCLE, 10);
            return;
        }
        boolean there = mob.climb(perch, true);
        double distance = mob.position().subtract(target.position()).horizontalDistance();
        if (there && left < 90 && distance > 1.5 && distance < FARTHEST_FROM_ABOVE && !someoneFlies(target)
                && mob.getSensing().hasLineOfSight(target)) {
            mob.perform(Gesture.LEAP);
            MobSwing.warn(mob, target, AttackDirection.TOP, mob.flight(target));
            leap(target);
        } else if (there && left % 8 == 0 && distance > FARTHEST_FROM_ABOVE && hopAfter(target)) {
            enter(Phase.WAIT, 100);
        } else if (left <= 0) {
            mob.letGo();
            enter(Phase.CIRCLE, 20);
        }
    }

    private boolean hopAfter(LivingEntity target) {
        return mob.across(target, ACROSS_TO, ACROSS);
    }
}
