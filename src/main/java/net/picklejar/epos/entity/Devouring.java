package net.picklejar.epos.entity;

import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.picklejar.epos.common.config.ModConfigs;
import org.jspecify.annotations.Nullable;

final class Devouring extends Goal {
    private static final int LOOKS_EVERY = 10;
    private static final int DRIVEN_OFF = 100;
    private static final int FIRST_BITE = 100;
    private static final int BITES_EVERY = 30;
    private static final float BITE = 1;
    private static final double REACH = 0.7;
    private static final double RUN = 1.2;
    private static final int BLOOD = 0x7A0C0C;

    private final Blindling mob;
    private @Nullable LivingEntity meal;
    private int bite;

    Devouring(Blindling mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    private boolean drivenOff() {
        return mob.getLastHurtByMob() != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < DRIVEN_OFF;
    }

    private boolean dares(LivingEntity one) {
        return Downed.is(one) && one.isAlive() && mob.canAttack(one) && !one.isInWater() && !FireFright.guards(mob, one) && Lure.wins(mob, one);
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || mob.flying() || drivenOff() || mob.getRandom().nextInt(reducedTickDelay(LOOKS_EVERY)) != 0) {
            return false;
        }
        Encounter encounter = Encounter.of(mob);
        double within = ModConfigs.getGameplay().getBlindlingLureBlocks();
        if (encounter == null || within <= 0) {
            return false;
        }
        meal = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(within, within / 2, within),
                one -> one != mob && encounter.eats(one) && dares(one)).stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        return meal != null;
    }

    @Override
    public boolean canContinueToUse() {
        return meal != null && mob.getTarget() == null && !drivenOff() && (mob.tickCount % LOOKS_EVERY != 0 ? meal.isAlive() && Downed.is(meal) : dares(meal));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        mob.letGo();
        bite = FIRST_BITE;
    }

    @Override
    public void stop() {
        meal = null;
        mob.getNavigation().stop();
        mob.perform(Gesture.NONE);
    }

    @Override
    public void tick() {
        if (meal == null) {
            return;
        }
        mob.getLookControl().setLookAt(meal, 30, 30);
        if (!mob.getBoundingBox().inflate(REACH, 1, REACH).intersects(meal.getBoundingBox())) {
            if (mob.performing() == Gesture.DIG) {
                mob.perform(Gesture.NONE);
            }
            if (mob.getNavigation().isDone() || mob.tickCount % LOOKS_EVERY == 0) {
                mob.getNavigation().moveTo(meal, RUN);
            }
            return;
        }
        mob.getNavigation().stop();
        if (mob.performing() != Gesture.DIG) {
            mob.perform(Gesture.DIG);
        }
        if (--bite <= 0 && mob.level() instanceof ServerLevel level) {
            bite = BITES_EVERY;
            meal.hurtServer(level, mob.damageSources().mobAttack(mob), BITE);
            mob.playSound(SoundEvents.GENERIC_EAT.value(), 1, mob.getVoicePitch() * 0.7F);
            level.sendParticles(new DustParticleOptions(BLOOD, 1), meal.getX(), meal.getY() + 0.3, meal.getZ(), 10, 0.25, 0.1, 0.25, 0.02);
        }
    }
}
